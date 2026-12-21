import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import joblib
import numpy as np
from fastapi.testclient import TestClient
import training
from app import app


def tiny_rows():
    rows = []
    rng = np.random.default_rng(42)
    for term in range(1, 5):
        for i in range(24):
            score = 30 + i * 2.5
            features = {f: None for f in training.FEATURES}
            features.update(attendance_pct=score+float(rng.normal()), prior_cgpa=score/10, quiz_avg_pct=score)
            rows.append({'term_id': term, 'checkpoint_week': 4, 'section': 'A' if i % 2 else 'B', 'features': features, 'final_score': score})
    return rows


def test_pipeline_missing_midterm_save_load(tmp_path):
    rows = tiny_rows()
    bundle = training.train_checkpoint(rows, trees=12)
    assert bundle['metrics']['train_terms'] == [1, 2]
    assert bundle['metrics']['validation_term'] == 3
    assert bundle['metrics']['test_term'] == 4
    assert bundle['metrics']['validation_recall'] >= .8
    path = tmp_path / 'model.joblib'
    joblib.dump(bundle, path)
    loaded = joblib.load(path)
    result = training.predict(loaded, [{'key': '1:2', 'features': rows[0]['features']}])[0]
    assert 0 <= result['score_low'] <= result['predicted_score'] <= result['score_high'] <= 100
    assert len(result['top_factors']) == 3
    assert result['risk_level'] == 'HIGH'


def test_threshold_reaches_recall():
    y = [1, 1, 1, 1, 1, 0, 0]
    p = [.9, .8, .7, .6, .3, .5, .1]
    t = training.select_threshold(y, p)
    assert training.classification_metrics(y, p, t)['recall'] >= .8
    assert t == .6


def test_zero_probability_threshold_still_reaches_recall():
    y = [1, 1, 0, 0]
    p = [0., .1, .1, 0.]
    t = training.select_threshold(y, p)
    assert t == 0
    assert training.classification_metrics(y, p, t)['recall'] >= .8


def test_internal_key_required(monkeypatch):
    monkeypatch.setenv('ML_INTERNAL_KEY', 'unit-test-key')
    client = TestClient(app)
    for path in ['/health', '/models']:
        assert client.get(path).status_code == 403
        assert client.get(path, headers={'X-Internal-Key': 'wrong'}).status_code == 403
        assert client.get(path, headers={'X-Internal-Key': 'unit-test-key'}).status_code == 200
    assert client.post('/train', json={'rows': []}).status_code == 403
    assert client.post('/predict', json={'checkpoint_week': 4, 'items': []}).status_code == 403


def test_future_term_values_do_not_enter_training():
    rows = tiny_rows()
    train, validation, test = training.split_terms(rows)
    assert max(r['term_id'] for r in train) < min(r['term_id'] for r in validation)
    assert max(r['term_id'] for r in validation) < min(r['term_id'] for r in test)


def test_calendar_order_wins_over_creation_order():
    rows = [{'term_id':i,'term_start':start} for i,start in [(40,'2021-07-01'),(10,'2022-01-01'),(30,'2022-07-01'),(20,'2023-01-01')]]
    train, validation, test = training.split_terms(rows)
    assert {r['term_id'] for r in train} == {40,10}
    assert validation[0]['term_id'] == 30
    assert test[0]['term_id'] == 20
