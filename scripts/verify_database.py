"""Integration checks against the seeded local database. Restores the edited mark."""
from db import connect

TABLES = ['fact_weekly_engagement', 'fact_assessment_score', 'fact_final_result']
with connect() as conn, conn.cursor() as c:
    # Bring pending imports/new test offerings into the warehouse before comparing repeats.
    c.execute('CALL spp_dw.etl_refresh()')
    while c.nextset(): pass
    def fingerprints():
        values = []
        for table in TABLES:
            c.execute(f'SELECT COUNT(*) n FROM spp_dw.{table}')
            count = c.fetchone()['n']
            c.execute(f'SELECT * FROM spp_dw.{table} ORDER BY 1,2,3')
            import hashlib, json
            digest = hashlib.sha256(json.dumps(c.fetchall(), default=str, sort_keys=True).encode()).hexdigest()
            values.append((count, digest))
        return values
    before = fingerprints()
    c.execute('CALL spp_dw.etl_refresh()')
    while c.nextset(): pass
    assert before == fingerprints(), 'ETL is not idempotent'
    c.execute('SELECT rows_loaded FROM spp_dw.etl_runs ORDER BY id DESC LIMIT 1')
    assert c.fetchone()['rows_loaded'] == 0
    print('PASS: second ETL preserves counts and checksums; rows_loaded=0')
    c.execute("SELECT sc.*,o.faculty_id FROM spp.assessment_scores sc JOIN spp.assessments m ON m.id=sc.assessment_id JOIN spp.course_offerings o ON o.id=m.offering_id WHERE o.status='OPEN' AND sc.marks_obtained<99 LIMIT 1")
    score = c.fetchone()
    c.execute('SET @app_user_id=%s', (score['faculty_id'],))
    try:
        c.execute('UPDATE spp.assessment_scores SET marks_obtained=marks_obtained+0.01 WHERE assessment_id=%s AND student_id=%s', (score['assessment_id'], score['student_id']))
        c.execute("SELECT actor_user_id FROM spp.audit_log WHERE entity='assessment_scores' ORDER BY id DESC LIMIT 1")
        assert c.fetchone()['actor_user_id'] == score['faculty_id']
        c.execute('CALL spp_dw.etl_refresh()')
        while c.nextset(): pass
        c.execute('SELECT rows_loaded FROM spp_dw.etl_runs ORDER BY id DESC LIMIT 1')
        assert c.fetchone()['rows_loaded'] == 2, 'Only the changed assessment fact should update (MySQL counts an update as 2)'
        print('PASS: a mark edit updates one warehouse fact and records the actor')
    finally:
        c.execute('UPDATE spp.assessment_scores SET marks_obtained=%s WHERE assessment_id=%s AND student_id=%s', (score['marks_obtained'], score['assessment_id'], score['student_id']))
        c.execute('SET @app_user_id=NULL')
        c.execute('CALL spp_dw.etl_refresh()')
        while c.nextset(): pass
    c.execute("SELECT sc.assessment_id,sc.student_id FROM spp.assessment_scores sc JOIN spp.assessments m ON m.id=sc.assessment_id JOIN spp.course_offerings o ON o.id=m.offering_id WHERE o.status='FINALIZED' LIMIT 1")
    finalized = c.fetchone()
    try:
        c.execute('UPDATE spp.assessment_scores SET marks_obtained=0 WHERE assessment_id=%s AND student_id=%s', (finalized['assessment_id'], finalized['student_id']))
        raise AssertionError('Finalized marks were editable')
    except Exception as exc:
        assert 'Offering is finalized' in str(exc), str(exc)
    print('PASS: database rejects edits in finalized offerings')
