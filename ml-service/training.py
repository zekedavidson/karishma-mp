"""Time-separated model selection, validation-only calibration and explanations."""
import json
import os
from datetime import datetime, timezone
from pathlib import Path
import joblib
import numpy as np
import pandas as pd
from sklearn.ensemble import RandomForestClassifier, RandomForestRegressor
from sklearn.impute import SimpleImputer
from sklearn.inspection import permutation_importance
from sklearn.linear_model import LogisticRegression, Ridge
from sklearn.metrics import mean_absolute_error, mean_squared_error, r2_score, precision_score, recall_score, f1_score, roc_auc_score, confusion_matrix, precision_recall_curve
from sklearn.pipeline import make_pipeline
from sklearn.preprocessing import StandardScaler

FEATURES = ['attendance_pct', 'attendance_trend', 'quiz_avg_pct', 'quiz_slope', 'quiz_std',
            'assignment_avg_pct', 'on_time_rate', 'avg_days_late', 'missing_count', 'midterm_pct',
            'has_prereqs', 'prereq_direct_avg_gp', 'prereq_min_gp', 'prereq_weighted_gp',
            'prereq_missing', 'prior_cgpa', 'subject_difficulty']
GRAPH_FEATURES = FEATURES[10:15]
CHECKPOINTS = [0, 4, 6, 8, 10, 12]
MODEL_DIR = Path(os.getenv('MODEL_DIR', Path(__file__).parent / 'models'))


def matrix(rows, features=FEATURES):
    return pd.DataFrame([r['features'] for r in rows]).reindex(columns=features).astype(float)


def split_terms(rows):
    terms = sorted({r['term_id'] for r in rows})
    starts = {r['term_id']: str(r['term_start']) for r in rows if r.get('term_start') is not None}
    if len(starts) == len(terms):
        terms.sort(key=lambda term: (starts[term], term))
    if len(terms) < 3:
        raise ValueError('At least three completed terms are required')
    return ([r for r in rows if r['term_id'] in set(terms[:-2])],
            [r for r in rows if r['term_id'] == terms[-2]],
            [r for r in rows if r['term_id'] == terms[-1]])


def candidates(trees=300):
    def linear(model):
        return make_pipeline(SimpleImputer(strategy='median', add_indicator=True, keep_empty_features=True), StandardScaler(), model)
    def forest(model):
        return make_pipeline(SimpleImputer(strategy='median', add_indicator=True, keep_empty_features=True), model)
    return ({'Ridge': linear(Ridge(alpha=10)),
             'RandomForest': forest(RandomForestRegressor(n_estimators=trees, min_samples_leaf=4, random_state=42, n_jobs=2))},
            {'LogisticRegression': linear(LogisticRegression(class_weight='balanced', max_iter=2000, random_state=42)),
             'RandomForest': forest(RandomForestClassifier(n_estimators=trees, min_samples_leaf=4, class_weight='balanced', random_state=42, n_jobs=2))})


def select_threshold(y, probabilities, target=.8):
    if len(np.unique(y)) < 2:
        raise ValueError('Validation term needs both outcome classes')
    _, recall, thresholds = precision_recall_curve(y, probabilities)
    eligible = thresholds[recall[:-1] >= target]
    return float(eligible.max()) if len(eligible) else 0.0


def regression_metrics(y, p):
    return {'mae': float(mean_absolute_error(y, p)), 'rmse': float(np.sqrt(mean_squared_error(y, p))), 'r2': float(r2_score(y, p))}


def classification_metrics(y, p, threshold):
    predicted = np.asarray(p) >= threshold
    return {'precision': float(precision_score(y, predicted, zero_division=0)),
            'recall': float(recall_score(y, predicted, zero_division=0)),
            'f1': float(f1_score(y, predicted, zero_division=0)),
            'roc_auc': float(roc_auc_score(y, p)) if len(np.unique(y)) == 2 else None,
            'confusion_matrix': confusion_matrix(y, predicted, labels=[0, 1]).tolist()}


def train_checkpoint(rows, at_risk_below=50, features=FEATURES, trees=300):
    train, validation, test = split_terms(rows)
    x, xv, xt = [matrix(part, features) for part in (train, validation, test)]
    y, yv, yt = [np.array([r['final_score'] for r in part]) for part in (train, validation, test)]
    risk, riskv, riskt = [a < at_risk_below for a in (y, yv, yt)]
    if min(len(np.unique(risk)), len(np.unique(riskv))) < 2:
        raise ValueError('Training and validation terms must each contain both classes')
    regressors, classifiers = candidates(trees)
    reg_scores, cls_scores = {}, {}
    for name, model in regressors.items():
        model.fit(x, y); reg_scores[name] = mean_absolute_error(yv, np.clip(model.predict(xv), 0, 100))
    for name, model in classifiers.items():
        model.fit(x, risk); cls_scores[name] = roc_auc_score(riskv, model.predict_proba(xv)[:, 1])
    reg_name, cls_name = min(reg_scores, key=reg_scores.get), max(cls_scores, key=cls_scores.get)
    reg, cls = regressors[reg_name], classifiers[cls_name]
    threshold = select_threshold(riskv, cls.predict_proba(xv)[:, 1])
    radius = float(np.percentile(np.abs(yv - np.clip(reg.predict(xv), 0, 100)), 80))
    importance = np.maximum(0, permutation_importance(reg, xv, yv, scoring='neg_mean_absolute_error', n_repeats=3, random_state=42).importances_mean)
    median = xv.median().fillna(0)
    iqr = (xv.quantile(.75) - xv.quantile(.25)).replace(0, 1).fillna(1)
    direction = xv.apply(lambda column: column.corr(pd.Series(yv, index=xv.index)) if column.nunique() > 1 else 0).fillna(0).apply(np.sign)
    metrics = {'regressor': reg_name, 'classifier': cls_name, 'threshold': threshold, 'band_radius': radius,
               'validation_mae': {k: float(v) for k, v in reg_scores.items()}, 'validation_auc': {k: float(v) for k, v in cls_scores.items()},
               'train_terms': sorted({r['term_id'] for r in train}), 'validation_term': validation[0]['term_id'], 'test_term': test[0]['term_id'],
               'regression': {name: regression_metrics(yt, np.clip(model.predict(xt), 0, 100)) for name, model in regressors.items()},
               'classification': {}, 'validation_recall': classification_metrics(riskv, cls.predict_proba(xv)[:, 1], threshold)['recall']}
    for name, model in classifiers.items():
        t = select_threshold(riskv, model.predict_proba(xv)[:, 1])
        metrics['classification'][name] = {**classification_metrics(riskt, model.predict_proba(xt)[:, 1], t), 'threshold': t}
    return {'regression': reg, 'classification': cls, 'features': list(features), 'threshold': threshold, 'radius': radius,
            'importance': importance.tolist(), 'median': median.to_dict(), 'iqr': iqr.to_dict(), 'direction': direction.to_dict(), 'metrics': metrics}


def explain(bundle, features):
    factors = []
    for i, name in enumerate(bundle['features']):
        value = features.get(name)
        if value is None or not np.isfinite(value):
            continue
        median = bundle['median'][name]
        impact = float(bundle['importance'][i] * (value - median) / bundle['iqr'][name] * bundle['direction'][name])
        factors.append({'feature': name, 'value': float(value), 'cohort_median': float(median), 'impact': impact})
    return sorted(factors, key=lambda f: f['impact'])[:3]


def predict(bundle, items):
    if not items:
        return []
    x = matrix(items, bundle['features'])
    scores = np.clip(bundle['regression'].predict(x), 0, 100)
    probabilities = bundle['classification'].predict_proba(x)[:, 1]
    results = []
    for item, score, p in zip(items, scores, probabilities):
        results.append({'key': item['key'], 'model_version': bundle.get('model_version', 'evaluation'),
            'predicted_score': round(float(score), 2), 'score_low': round(float(max(0, score-bundle['radius'])), 2),
            'score_high': round(float(min(100, score+bundle['radius'])), 2), 'risk_probability': round(float(p), 6),
            'risk_level': 'HIGH' if p >= bundle['threshold'] else ('MEDIUM' if p >= bundle['threshold']/2 else 'LOW'),
            'top_factors': explain(bundle, item['features'])})
    return results


def train_all(rows, at_risk_below=50):
    version = datetime.now(timezone.utc).strftime('%Y%m%dT%H%M%S%fZ')
    target = MODEL_DIR / version
    target.mkdir(parents=True, exist_ok=False)
    metrics = {}
    for cp in CHECKPOINTS:
        part = [r for r in rows if r['checkpoint_week'] == cp]
        if not part:
            raise ValueError(f'No training rows for checkpoint {cp}')
        bundle = train_checkpoint(part, at_risk_below)
        bundle['model_version'] = version
        joblib.dump(bundle, target / f'checkpoint_{cp}.joblib')
        metrics[str(cp)] = bundle['metrics']
        print(f'Checkpoint {cp}: validation MAE={bundle["metrics"]["validation_mae"]}, AUC={bundle["metrics"]["validation_auc"]}', flush=True)
    (target / 'metrics.json').write_text(json.dumps(metrics, indent=2), encoding='utf-8')
    temporary = MODEL_DIR / 'current.tmp'
    temporary.write_text(version, encoding='utf-8')
    temporary.replace(MODEL_DIR / 'current.txt')
    return {'model_version': version, 'metrics_by_checkpoint': metrics}


def load_bundle(checkpoint):
    pointer = MODEL_DIR / 'current.txt'
    if not pointer.exists():
        raise FileNotFoundError('Train models before requesting predictions')
    version = pointer.read_text(encoding='utf-8').strip()
    return joblib.load(MODEL_DIR / version / f'checkpoint_{checkpoint}.joblib')


def models():
    if not MODEL_DIR.exists():
        return []
    current = (MODEL_DIR / 'current.txt').read_text().strip() if (MODEL_DIR / 'current.txt').exists() else None
    return [{'model_version': p.parent.name, 'active': p.parent.name == current, 'metrics_by_checkpoint': json.loads(p.read_text())}
            for p in sorted(MODEL_DIR.glob('*/metrics.json'), reverse=True)]
