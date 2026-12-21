"""Load an isolated 20-batch database and measure actual faculty query timings."""
import argparse
import json
import re
import statistics
import sys
import time
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(ROOT/'scripts'))
sys.path.insert(0,str(ROOT/'samples'))
from db import connect,execute_file
from generate import generate


def main(batches):
    out=ROOT/'samples'/'benchmark';out.mkdir(exist_ok=True)
    with connect(root=True) as conn,conn.cursor() as c:
        c.execute("SELECT COUNT(*) n FROM information_schema.tables WHERE table_schema='spp_benchmark'")
        if c.fetchone()['n']==0:
            generate(batches,out)
            for source in [ROOT/'database/schema.sql',ROOT/'database/seed.sql',out/'seed_generated.sql',ROOT/'database/dw_schema.sql',ROOT/'database/etl.sql']:
                text=source.read_text(encoding='utf-8')
                text=re.sub(r'\bspp_dw\b','spp_dw_benchmark',text)
                text=re.sub(r'\bspp\b','spp_benchmark',text)
                target=out/('load_'+source.name);target.write_text(text,encoding='utf-8');execute_file(conn,target)
            c.execute('CALL spp_dw_benchmark.etl_refresh()')
            while c.nextset():pass
        c.execute('SELECT COUNT(*) n FROM spp_benchmark.students');actual=c.fetchone()['n']//60
        if actual!=batches:raise RuntimeError(f'Existing benchmark schema contains {actual} batches, requested {batches}; use a fresh dedicated MySQL instance to change its size.')
        c.execute("SELECT MAX(id) id FROM spp_benchmark.course_offerings WHERE status='FINALIZED'");oid=c.fetchone()['id']
        oltp='''SELECT cs.week_no,100*SUM(a.status IN ('PRESENT','LATE'))/NULLIF(SUM(a.status<>'EXCUSED'),0) avg_attendance_pct,
            (SELECT AVG(sc.marks_obtained/m.max_marks*100) FROM spp_benchmark.assessments m JOIN spp_benchmark.assessment_scores sc ON sc.assessment_id=m.id WHERE m.offering_id=cs.offering_id AND m.week_no=cs.week_no AND m.type='QUIZ') avg_quiz_pct
            FROM spp_benchmark.class_sessions cs JOIN spp_benchmark.attendance a ON a.session_id=cs.id WHERE cs.offering_id=%s GROUP BY cs.offering_id,cs.week_no ORDER BY cs.week_no'''
        warehouse='''SELECT week_no,avg_attendance_pct,avg_quiz_pct FROM spp_dw_benchmark.agg_offering_week a JOIN spp_dw_benchmark.dim_offering o USING(offering_key) WHERE o.offering_id=%s ORDER BY week_no'''
        result={'batches':batches,'students':actual*60,'repetitions':15,'offering_id':oid}
        for name,sql in [('oltp',oltp),('warehouse',warehouse)]:
            c.execute(sql,(oid,));c.fetchall()
            times=[]
            for _ in range(15):
                start=time.perf_counter();c.execute(sql,(oid,));c.fetchall();times.append((time.perf_counter()-start)*1000)
            c.execute('EXPLAIN FORMAT=JSON '+sql,(oid,))
            result[name+'_explain']=json.loads(next(iter(c.fetchone().values())))
            result[name+'_ms']=statistics.median(times)
        destination=Path(__file__).parent/'results';destination.mkdir(exist_ok=True)
        (destination/'query-benchmark.json').write_text(json.dumps(result,indent=2),encoding='utf-8')
        print({k:v for k,v in result.items() if not k.endswith('_explain')})


if __name__=='__main__':
    parser=argparse.ArgumentParser();parser.add_argument('--batches',type=int,default=20);main(parser.parse_args().batches)
