"""Real HTTP + database smoke and security tests. Uses only synthetic local records."""
import os
import time
import httpx
from db import connect, ROOT

BASE='http://127.0.0.1:'+os.getenv('SERVER_PORT','8080')
PASSWORD=os.environ['DEMO_PASSWORD']


def client(email,password=PASSWORD):
    c=httpx.Client(base_url=BASE,timeout=120)
    r=c.post('/api/auth/login',json={'email':email,'password':password});r.raise_for_status()
    c.headers['Authorization']='Bearer '+r.json()['token']
    return c


def good(c,method,path,**kwargs):
    r=c.request(method,path,**kwargs)
    assert r.status_code==200,(path,r.status_code,r.text[:400])
    return r.json()


def main():
    admin,faculty,student=[client(email) for email in ['admin@spp.local','faculty1@spp.local','2026cs016@spp.local']]
    offerings=good(admin,'GET','/api/admin/offerings')
    own=next(o for o in offerings if o['term_status']=='IN_PROGRESS' and o['faculty_id']==2 and o['section']=='A')
    foreign=next(o for o in offerings if o['term_status']=='IN_PROGRESS' and o['faculty_id']!=2)
    assert student.get('/api/faculty/offerings').status_code==403
    assert faculty.get('/api/admin/users').status_code==403
    assert admin.get('/api/student/overview').status_code==403
    assert faculty.get(f'/api/faculty/offerings/{foreign["id"]}/students').status_code==403
    sem3=next(o for o in offerings if o['term_status']=='IN_PROGRESS' and o['semester_no']==3)
    assert student.get(f'/api/student/subjects/{sem3["id"]}').status_code==403
    overview=good(student,'GET','/api/student/overview?studentId=100')
    assert overview['student']['roll_no']=='2026CS016'
    assert len(overview['subjects'])==5 and all(s['prediction'] for s in overview['subjects'])
    oid=overview['subjects'][0]['offering']['id']
    scenario=good(student,'POST',f'/api/student/subjects/{oid}/what-if',json={'attendance_pct':100,'upcoming_quiz_pct':90,'upcoming_assignment_pct':90})
    assert 0<=scenario['projected']['predicted_score']<=100
    assert len(good(student,'GET','/api/student/graph')['nodes'])==15
    print('PASS: role matrix, faculty and student ownership, overview, what-if, and graph',flush=True)
    for kind in ['attendance','scores']:
        with (ROOT/'samples'/f'import_{kind}.csv').open('rb') as f:
            result=good(faculty,'POST',f'/api/faculty/offerings/{own["id"]}/import?kind={kind}',files={'file':(f'import_{kind}.csv',f,'text/csv')})
            assert result['imported']==30
    data=good(faculty,'GET',f'/api/faculty/offerings/{own["id"]}/entry')
    score=data['scores'][0];assessment=next(m for m in data['assessments'] if m['id']==score['assessment_id']);s=next(s for s in data['students'] if s['user_id']==score['student_id'])
    bad=f'assessment_title,roll_no,marks,submitted_at\n{assessment["title"]},{s["roll_no"]},1,2026-07-18 00:00:00\n{assessment["title"]},NOT_ENROLLED,1,2026-07-18 00:00:00\n'
    r=faculty.post(f'/api/faculty/offerings/{own["id"]}/import?kind=scores',files={'file':('bad.csv',bad,'text/csv')})
    assert r.status_code==400 and r.json()['details'][0]['line']==3
    after=good(faculty,'GET',f'/api/faculty/offerings/{own["id"]}/entry')
    assert next(v for v in after['scores'] if v['assessment_id']==score['assessment_id'] and v['student_id']==score['student_id'])['marks_obtained']==score['marks_obtained']
    alerts=good(faculty,'GET','/api/faculty/alerts')
    if alerts:good(faculty,'PUT',f'/api/faculty/alerts/{alerts[0]["id"]}',json={'status':'ACKNOWLEDGED','note':'Synthetic demo: arrange a supportive check-in.'})
    print('PASS: both sample CSVs, all-or-nothing invalid CSV, row errors, and alert acknowledgement',flush=True)
    stamp=str(int(time.time()))
    email='smoke'+stamp+'@spp.local';new_password='TemporaryAcademic42!'
    user={'name':'Synthetic Smoke Student','email':email,'role':'STUDENT','temporaryPassword':new_password,'rollNo':'SMOKE'+stamp,'batchYear':2026,'section':'T','lateralEntry':False,'active':True}
    uid=good(admin,'POST','/api/admin/users',json=user)['id']
    temp=client(email,new_password)
    r=temp.get('/api/student/overview');assert r.status_code==403 and r.json()['code']=='PASSWORD_CHANGE_REQUIRED'
    good(temp,'POST','/api/auth/change-password',json={'currentPassword':new_password,'newPassword':'PersonalAcademic42!'})
    assert temp.get('/api/student/overview').status_code==401
    temp=client(email,'PersonalAcademic42!');good(temp,'GET','/api/student/overview')
    good(temp,'POST','/api/auth/logout');assert temp.get('/api/student/overview').status_code==401
    temp=client(email,'PersonalAcademic42!')
    user.update(id=uid,role='FACULTY');user.pop('temporaryPassword',None)
    good(admin,'PUT','/api/admin/users',json=user)
    assert temp.get('/api/student/overview').status_code==401
    # A dedicated new term/offering verifies missing marks and grade boundaries.
    tid=good(admin,'POST','/api/admin/terms',json={'name':'Smoke '+stamp,'startDate':'2026-01-05','status':'PLANNED'})['id']
    test_oid=good(admin,'POST','/api/admin/offerings',json={'subjectId':1,'termId':tid,'section':'T'+stamp[-6:],'facultyId':2})['id']
    good(admin,'POST',f'/api/admin/offerings/{test_oid}/enrollments',json={'studentIds':[uid]})
    first=None
    for kind,weight in [('QUIZ',15),('ASSIGNMENT',15),('MIDTERM',20),('END_SEM',50)]:
        mid=good(faculty,'POST',f'/api/faculty/offerings/{test_oid}/assessments',json={'type':kind,'title':kind,'maxMarks':100,'weight':weight,'dueDate':'2026-01-10','weekNo':1})['id']
        first=first or mid
        if kind!='END_SEM':good(faculty,'PUT',f'/api/faculty/assessments/{mid}/scores',json=[{'studentId':uid,'marks':80,'submittedAt':'2026-01-10T00:00:00','status':'SUBMITTED'}])
    good(faculty,'POST',f'/api/faculty/offerings/{test_oid}/finalize')
    assert faculty.put(f'/api/faculty/assessments/{first}/scores',json=[{'studentId':uid,'marks':20,'submittedAt':None,'status':'MISSING'}]).status_code==409
    with connect() as conn,conn.cursor() as c:
        c.execute('SELECT final_score,grade FROM spp.final_results WHERE offering_id=%s',(test_oid,));r=c.fetchone();assert float(r['final_score'])==40 and r['grade']=='P'
        c.execute("SELECT actor_user_id FROM spp.audit_log WHERE entity='final_results' ORDER BY id DESC LIMIT 1");assert c.fetchone()['actor_user_id']==2
    user['active']=False;good(admin,'PUT','/api/admin/users',json=user)
    print('PASS: forced password change, logout and role-change revocation, missing-score finalization, 409, and audit actor',flush=True)
    # Account lockout on a second isolated synthetic account.
    locked={'name':'Synthetic Lockout Check','email':'lock'+stamp+'@spp.local','role':'FACULTY','temporaryPassword':new_password,'active':True}
    lock_id=good(admin,'POST','/api/admin/users',json=locked)['id']
    with httpx.Client(base_url=BASE) as anon:
        for _ in range(5):assert anon.post('/api/auth/login',json={'email':locked['email'],'password':'incorrect'}).status_code==401
        assert anon.post('/api/auth/login',json={'email':locked['email'],'password':new_password}).status_code==401
    locked.update(id=lock_id,active=False);locked.pop('temporaryPassword');good(admin,'PUT','/api/admin/users',json=locked)
    with connect() as conn,conn.cursor() as c:
        c.execute("SELECT student_id,offering_id,type,checkpoint_week,COUNT(*) n FROM spp.alerts GROUP BY student_id,offering_id,type,checkpoint_week HAVING n>1");assert not c.fetchall()
        c.execute("SELECT COUNT(*) n FROM spp.enrollments e JOIN spp.course_offerings o ON o.id=e.offering_id JOIN spp.terms t ON t.id=o.term_id WHERE t.status='IN_PROGRESS'");expected=c.fetchone()['n']
        c.execute("SELECT COUNT(DISTINCT p.student_key,p.offering_key) n FROM spp_dw.fact_prediction p JOIN spp_dw.dim_offering o USING(offering_key) JOIN spp_dw.dim_term t USING(term_key) WHERE t.status='IN_PROGRESS' AND p.checkpoint_week=8");assert c.fetchone()['n']==expected
        for scenario,kind in [('LATERAL_ENTRY','PREREQ_GAP'),('HIGH_SCORE_LOW_ATTENDANCE','ATTENDANCE_SHORTAGE'),('DECLINE_AFTER_WEEK_5','RISK_UP')]:
            import csv
            edge=[r for r in csv.DictReader((ROOT/'samples/edge_cases.csv').open()) if r['scenario']==scenario]
            found=0
            for row in edge:
                c.execute('SELECT COUNT(*) n FROM spp.alerts a JOIN spp.students s ON s.user_id=a.student_id WHERE s.roll_no=%s AND a.offering_id=%s AND a.type=%s',(row['roll_no'],row['offering_id'],kind));found+=c.fetchone()['n']
            assert found>0,(scenario,kind)
    print('PASS: lockout, prediction coverage, deduplicated alerts, and all requested alert edge cases',flush=True)
    for c in [admin,faculty,student,temp]:c.close()


if __name__=='__main__':main()
