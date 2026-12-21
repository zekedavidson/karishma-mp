"""One-command, read-only evaluation on the newest completed term."""
import json
import sys
from pathlib import Path
from collections import defaultdict
import numpy as np
import matplotlib
matplotlib.use('Agg')
import matplotlib.pyplot as plt
import pandas as pd

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / 'scripts'))
sys.path.insert(0, str(ROOT / 'ml-service'))
from db import connect
import training

OUT = Path(__file__).parent / 'results'
OUT.mkdir(exist_ok=True)
plt.rcParams.update({'font.family':'DejaVu Sans','axes.spines.top':False,'axes.spines.right':False,'figure.dpi':140})


def markdown_table(headers, rows):
    def cell(v):
        return f'{v:.3f}' if isinstance(v, (float, np.floating)) else str(v)
    return '| ' + ' | '.join(headers) + ' |\n|' + '|'.join(['---']*len(headers)) + '|\n' + '\n'.join('| '+' | '.join(cell(v) for v in row)+' |' for row in rows)


def load():
    with connect(readonly=True) as conn, conn.cursor() as cursor:
        cursor.execute('SELECT current_user() db_user')
        identity = cursor.fetchone()['db_user']
        cursor.execute('SHOW GRANTS')
        grants = str(cursor.fetchall()).upper()
        if any(word in grants for word in ['ALL PRIVILEGES', 'INSERT,', 'UPDATE,', 'DELETE,']):
            raise RuntimeError('Evaluation requires a SELECT-only database user')
        cursor.execute('''SELECT f.*,r.final_score,o.section,o.subject_key,t.start_date,t.term_id,s.lateral_entry
            FROM spp_dw.fact_feature_snapshot f JOIN spp_dw.fact_final_result r USING(student_key,offering_key)
            JOIN spp_dw.dim_offering o USING(offering_key) JOIN spp_dw.dim_term t USING(term_key)
            JOIN spp_dw.dim_student s USING(student_key) WHERE t.status='COMPLETED' ''')
        records = cursor.fetchall()
        cursor.execute('''SELECT o.subject_key,t.start_date,r.final_score FROM spp_dw.fact_final_result r
            JOIN spp_dw.dim_offering o USING(offering_key) JOIN spp_dw.dim_term t USING(term_key) WHERE t.status='COMPLETED' ''')
        historical_results = cursor.fetchall()
        cursor.execute('SELECT at_risk_below FROM spp.settings WHERE id=1')
        threshold = float(cursor.fetchone()['at_risk_below'])
    rows = []
    historical_means = {}
    for subject,start in {(r['subject_key'],r['start_date']) for r in records}:
        past = [float(h['final_score']) for h in historical_results if h['subject_key']==subject and h['start_date']<start]
        historical_means[subject,start] = float(np.mean(past)) if past else None
    for r in records:
        rows.append({'checkpoint_week':r['checkpoint_week'],'term_id':r['term_id'],'term_start':str(r['start_date']),'section':r['section'],
            'lateral_entry':bool(r['lateral_entry']), 'key':f"{r['student_key']}:{r['offering_key']}",
            'features':{f:float(r[f]) if r[f] is not None else None for f in training.FEATURES},'final_score':float(r['final_score']),
            'historical_mean':historical_means[r['subject_key'],r['start_date']]})
    if not rows:
        raise RuntimeError('No snapshots. Run admin ETL first.')
    return rows, threshold, identity


def main():
    rows, threshold, identity = load()
    regression, classification, ablation, groups, early, lead = [], [], [], [], [], defaultdict(list)
    test_at_risk = set()
    confusion = []
    metadata = {}
    for cp in training.CHECKPOINTS:
        print('Evaluating checkpoint', cp, flush=True)
        part = [r for r in rows if r['checkpoint_week']==cp]
        train, validation, test = training.split_terms(part)
        bundle = training.train_checkpoint(part, threshold)
        no_graph = training.train_checkpoint(part, threshold, features=[f for f in training.FEATURES if f not in training.GRAPH_FEATURES])
        y = np.array([r['final_score'] for r in test]); risk=y<threshold
        train_mean=float(np.mean([r['final_score'] for r in train]))
        history=np.array([r['historical_mean'] if r['historical_mean'] is not None else train_mean for r in test])
        projected=[]
        for r, fallback in zip(test,history):
            values=[(r['features'][key], weight) for key,weight in [('quiz_avg_pct',15),('assignment_avg_pct',15),('midterm_pct',20)] if r['features'][key] is not None]
            projected.append(sum(v*w for v,w in values)/sum(w for _,w in values) if values else fallback)
        for name, prediction in [('Historical subject mean',history),('Internal marks projected',projected)]:
            metrics=training.regression_metrics(y,prediction)
            regression.append([cp,name,metrics['mae'],metrics['rmse'],metrics['r2']])
        for name,metrics in bundle['metrics']['regression'].items():
            regression.append([cp,name,metrics['mae'],metrics['rmse'],metrics['r2']])
        for name,metrics in bundle['metrics']['classification'].items():
            classification.append([cp,name,metrics['precision'],metrics['recall'],metrics['f1'],metrics['roc_auc'],metrics['threshold']])
            confusion.append({'checkpoint':cp,'model':name,'matrix':metrics['confusion_matrix']})
        xt=training.matrix(test)
        pred=np.clip(bundle['regression'].predict(xt),0,100)
        prob=bundle['classification'].predict_proba(xt)[:,1]
        chosen=training.classification_metrics(risk,prob,bundle['threshold'])
        selected=training.regression_metrics(y,pred)
        ablated_pred=np.clip(no_graph['regression'].predict(training.matrix(test,no_graph['features'])),0,100)
        ablated_risk=no_graph['classification'].predict_proba(training.matrix(test,no_graph['features']))[:,1]
        ablation.append([cp,selected['mae'],training.regression_metrics(y,ablated_pred)['mae'],chosen['recall'],training.classification_metrics(risk,ablated_risk,no_graph['threshold'])['recall']])
        early.append([cp,selected['mae'],chosen['recall']])
        for i,r in enumerate(test):
            if risk[i]:
                test_at_risk.add(r['key'])
                if prob[i]>=bundle['threshold']:
                    lead[r['key']].append(cp)
        for group_key in ['section','lateral_entry']:
            for value in sorted({str(r[group_key]) for r in test}):
                idx=[i for i,r in enumerate(test) if str(r[group_key])==value]
                metrics=training.regression_metrics(y[idx],pred[idx])
                groups.append([cp,group_key,value,len(idx),metrics['mae'],metrics['rmse']])
        metadata[str(cp)]=bundle['metrics']
    df=pd.DataFrame(early,columns=['week','mae','recall'])
    fig,axes=plt.subplots(1,2,figsize=(10,4))
    axes[0].plot(df.week,df.recall,marker='o',color='#326a51');axes[0].set(xlabel='Checkpoint week',ylabel='At-risk recall',ylim=(0,1.05),title='How early can support begin?')
    axes[1].plot(df.week,df.mae,marker='o',color='#a76a37');axes[1].set(xlabel='Checkpoint week',ylabel='Mean absolute error (score points)',title='How estimates improve')
    for ax in axes:ax.set_xticks(training.CHECKPOINTS);ax.grid(alpha=.15)
    fig.tight_layout();fig.savefig(OUT/'early-warning.png');plt.close(fig)
    fig,ax=plt.subplots(figsize=(7,4));ab=pd.DataFrame(ablation,columns=['week','with','without','recall_with','recall_without']);ax.plot(ab.week,ab['with'],marker='o',label='With prerequisite features',color='#326a51');ax.plot(ab.week,ab.without,marker='o',label='Without prerequisite features',color='#aa7650');ax.set(xlabel='Checkpoint week',ylabel='Test MAE',title='Prerequisite-feature ablation');ax.legend();fig.tight_layout();fig.savefig(OUT/'ablation.png');plt.close(fig)
    fig,axes=plt.subplots(2,3,figsize=(10,6));
    for ax,cp in zip(axes.flat,training.CHECKPOINTS):
        selected_name=metadata[str(cp)]['classifier'];cm=np.array(next(r['matrix'] for r in confusion if r['checkpoint']==cp and r['model']==selected_name));ax.imshow(cm,cmap='Greens');ax.set(title=f'Week {cp}',xlabel='Predicted',ylabel='Actual',xticks=[0,1],yticks=[0,1],xticklabels=['Below threshold: no','Below threshold: yes'],yticklabels=['No','Yes']);ax.tick_params(axis='x',labelsize=6)
        for (i,j),value in np.ndenumerate(cm):ax.text(j,i,str(value),ha='center',va='center',color='white' if value>cm.max()/2 else 'black')
    fig.tight_layout();fig.savefig(OUT/'confusion-matrices.png');plt.close(fig)
    warning=[16-min(cps) for cps in lead.values() if cps]
    median=float(np.median(warning)) if warning else 0
    coverage=len(lead)/len(test_at_risk) if test_at_risk else 0
    benchmark_path=OUT/'query-benchmark.json'
    benchmark=json.loads(benchmark_path.read_text()) if benchmark_path.exists() else None
    text=['# Evaluation results','',f'Read-only account: `{identity}`. Test term: {max(r["term_id"] for r in rows)}. At-risk outcome: final score < {threshold}. Seed: 42.',
        '\n## Regression\n',markdown_table(['Week','Model / baseline','MAE','RMSE','R²'],regression),
        '\n## Classification\n',markdown_table(['Week','Model','Precision','Recall','F1','ROC-AUC','Threshold'],classification),
        '\n## Early warning\n','![Early warning](early-warning.png)',markdown_table(['Week','Selected model MAE','Selected model recall'],early),
        f'\nMedian warning among flagged at-risk enrollments: **{median:.1f} weeks** before week 16. Coverage: **{coverage:.1%}** ({len(lead)} / {len(test_at_risk)}). Never-flagged cases are excluded from the median and included in coverage.',
        '\n## Ablation\n',markdown_table(['Week','MAE with graph','MAE without graph','Recall with graph','Recall without graph'],ablation),'![Ablation](ablation.png)',
        '\n## Group error\n',markdown_table(['Week','Grouping','Value','N','MAE','RMSE'],groups),
        '\n## Confusion matrices\n','Rows: actual [not-at-risk, at-risk]; columns: predicted [not-at-risk, at-risk].','![Confusion matrices](confusion-matrices.png)',
        '\n## Query benchmark\n',markdown_table(['Dataset','OLTP median ms','Warehouse median ms','Repetitions'],[[f'{benchmark["batches"]} batches',benchmark['oltp_ms'],benchmark['warehouse_ms'],benchmark['repetitions']]]) if benchmark else 'Not measured in this run. Run `python evaluation/benchmark.py --batches 20`, then rerun evaluation. No timings are inferred.',
        '\n## Limitations\n','All people, engagement and outcomes are synthetic. The simulator encodes ability and prerequisite relationships, so strong accuracy or apparent graph benefits do not establish real-world validity. The newest completed term may contain a different semester mix from training. Group checks cover section and lateral entry only, with small samples; they are not a comprehensive fairness assessment. Validation recall is calibrated to at least 0.8; test recall can be lower. Score bands are empirical validation residual bands, not guaranteed individual coverage. Predictions must remain advisory.']
    (OUT/'results.md').write_text('\n'.join(text),encoding='utf-8')
    (OUT/'metrics.json').write_text(json.dumps({'checkpoints':metadata,'confusion':confusion,'lead_time_median':median,'lead_time_coverage':coverage},indent=2),encoding='utf-8')
    print('Wrote',OUT/'results.md',flush=True)


if __name__=='__main__':main()
