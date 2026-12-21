"""A demo week override must not expose a prediction from a later checkpoint."""
import os
import httpx
from db import connect

base='http://127.0.0.1:'+os.getenv('SERVER_PORT','8080')
password=os.environ['DEMO_PASSWORD']
with httpx.Client(base_url=base,timeout=60) as admin,httpx.Client(base_url=base,timeout=60) as student:
    for client,email in [(admin,'admin@spp.local'),(student,'2026cs016@spp.local')]:
        r=client.post('/api/auth/login',json={'email':email,'password':password});r.raise_for_status();client.headers['Authorization']='Bearer '+r.json()['token']
    old=admin.get('/api/admin/settings').json()
    body={'atRiskBelow':old['at_risk_below'],'attendanceRequired':old['attendance_required'],'currentWeekOverride':old['current_week_override']}
    try:
        for week in [4,0]:
            changed={**body,'currentWeekOverride':week}
            admin.put('/api/admin/settings',json=changed).raise_for_status()
            r=student.get('/api/student/overview');r.raise_for_status();overview=r.json()
            assert overview['week']==week
            assert all(s['prediction']['checkpoint_week']<=week for s in overview['subjects'])
            if week==0:
                for subject in overview['subjects']:
                    assert all(subject['features'][f] is None for f in ['attendance_pct','quiz_avg_pct','midterm_pct','subject_difficulty'])
        print('PASS: week override hides later predictions; week 0 exposes history-only features')
    finally:
        r=admin.put('/api/admin/settings',json=body)
        if r.status_code!=200:
            with connect() as conn,conn.cursor() as c:
                c.execute('UPDATE spp.settings SET current_week_override=%s WHERE id=1',(old['current_week_override'],))
        assert r.status_code==200, 'Restored week directly, but settings API failed'
