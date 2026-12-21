USE spp_dw;
DELIMITER $$
CREATE PROCEDURE etl_refresh()
main: BEGIN
 DECLARE last_watermark DATETIME(6) DEFAULT '1970-01-01';
 DECLARE next_watermark DATETIME(6);
 DECLARE run_id BIGINT;
 DECLARE loaded INT DEFAULT 0;
 DECLARE lock_ok INT DEFAULT 0;
 DECLARE EXIT HANDLER FOR SQLEXCEPTION
 BEGIN
  ROLLBACK;
  UPDATE etl_runs SET status='FAILED',finished_at=NOW(6),message='ETL rolled back; inspect database error' WHERE id=run_id;
  DO RELEASE_LOCK('spp.etl');
  RESIGNAL;
 END;
 SELECT GET_LOCK('spp.etl',0) INTO lock_ok;
 IF lock_ok<>1 THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='ETL is already running'; END IF;
 SELECT COALESCE(MAX(watermark),'1970-01-01') INTO last_watermark FROM etl_runs WHERE status='SUCCESS';
 SET next_watermark=NOW(6);
 INSERT INTO etl_runs(started_at,watermark,status) VALUES(next_watermark,next_watermark,'RUNNING');
 SET run_id=LAST_INSERT_ID();
 START TRANSACTION;
 INSERT INTO dim_student(student_id,roll_no,batch_year,section,lateral_entry)
 SELECT user_id,roll_no,batch_year,section,lateral_entry FROM spp.students s WHERE TRUE
 ON DUPLICATE KEY UPDATE roll_no=VALUES(roll_no),batch_year=VALUES(batch_year),section=VALUES(section),lateral_entry=VALUES(lateral_entry);
 INSERT INTO dim_subject(subject_id,code,credits,semester_no)
 SELECT id,code,credits,semester_no FROM spp.subjects WHERE TRUE
 ON DUPLICATE KEY UPDATE code=VALUES(code),credits=VALUES(credits),semester_no=VALUES(semester_no);
 INSERT INTO dim_term(term_id,start_date,status)
 SELECT id,start_date,status FROM spp.terms WHERE TRUE ON DUPLICATE KEY UPDATE status=VALUES(status),start_date=VALUES(start_date);
 INSERT INTO dim_offering(offering_id,subject_key,term_key,section,faculty_id)
 SELECT o.id,s.subject_key,t.term_key,o.section,o.faculty_id FROM spp.course_offerings o JOIN dim_subject s ON s.subject_id=o.subject_id JOIN dim_term t ON t.term_id=o.term_id WHERE TRUE
 ON DUPLICATE KEY UPDATE subject_key=VALUES(subject_key),term_key=VALUES(term_key),section=VALUES(section),faculty_id=VALUES(faculty_id);
 DROP TEMPORARY TABLE IF EXISTS affected;
 CREATE TEMPORARY TABLE affected(offering_key BIGINT,student_key BIGINT,PRIMARY KEY(offering_key,student_key));
 INSERT IGNORE INTO affected
 SELECT o.offering_key,s.student_key FROM spp.enrollments e JOIN dim_offering o ON o.offering_id=e.offering_id JOIN dim_student s ON s.student_id=e.student_id
 WHERE last_watermark='1970-01-01' OR NOT EXISTS(SELECT 1 FROM fact_weekly_engagement f WHERE f.offering_key=o.offering_key AND f.student_key=s.student_key);
 INSERT IGNORE INTO affected
 SELECT o.offering_key,s.student_key FROM spp.etl_changes c JOIN dim_offering o ON o.offering_id=c.offering_id JOIN dim_student s ON s.student_id=c.student_id
 WHERE c.changed_at>=last_watermark AND c.changed_at<next_watermark;
 INSERT INTO fact_weekly_engagement
 SELECT a.offering_key,a.student_key,weeks.week_no,
   (SELECT COUNT(*) FROM spp.class_sessions cs LEFT JOIN spp.attendance atn ON atn.session_id=cs.id AND atn.student_id=s.student_id WHERE cs.offering_id=o.offering_id AND cs.week_no=weeks.week_no AND COALESCE(atn.status,'ABSENT')<>'EXCUSED'),
   (SELECT COUNT(*) FROM spp.class_sessions cs JOIN spp.attendance atn ON atn.session_id=cs.id AND atn.student_id=s.student_id WHERE cs.offering_id=o.offering_id AND cs.week_no=weeks.week_no AND atn.status IN ('PRESENT','LATE')),
   (SELECT COUNT(*) FROM spp.assessments m WHERE m.offering_id=o.offering_id AND m.week_no=weeks.week_no AND m.type='ASSIGNMENT'),
   (SELECT COUNT(*) FROM spp.assessments m JOIN spp.assessment_scores sc ON sc.assessment_id=m.id AND sc.student_id=s.student_id WHERE m.offering_id=o.offering_id AND m.week_no=weeks.week_no AND m.type='ASSIGNMENT' AND sc.status='SUBMITTED'),
   (SELECT COUNT(*) FROM spp.assessments m JOIN spp.assessment_scores sc ON sc.assessment_id=m.id AND sc.student_id=s.student_id WHERE m.offering_id=o.offering_id AND m.week_no=weeks.week_no AND m.type='ASSIGNMENT' AND sc.status='LATE'),
   (SELECT COUNT(*) FROM spp.assessments m LEFT JOIN spp.assessment_scores sc ON sc.assessment_id=m.id AND sc.student_id=s.student_id WHERE m.offering_id=o.offering_id AND m.week_no=weeks.week_no AND m.type='ASSIGNMENT' AND COALESCE(sc.status,'MISSING')='MISSING')
 FROM affected a JOIN dim_student s USING(student_key) JOIN dim_offering o USING(offering_key)
 CROSS JOIN (SELECT 1 week_no UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4 UNION ALL SELECT 5 UNION ALL SELECT 6 UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9 UNION ALL SELECT 10 UNION ALL SELECT 11 UNION ALL SELECT 12 UNION ALL SELECT 13 UNION ALL SELECT 14 UNION ALL SELECT 15 UNION ALL SELECT 16) weeks
 WHERE TRUE ON DUPLICATE KEY UPDATE sessions_held=VALUES(sessions_held),sessions_attended=VALUES(sessions_attended),assignments_due=VALUES(assignments_due),on_time=VALUES(on_time),late=VALUES(late),missing=VALUES(missing);
 SET loaded=loaded+ROW_COUNT();
 DELETE f FROM fact_assessment_score f JOIN affected a ON a.offering_key=f.offering_key AND a.student_key=f.student_key LEFT JOIN spp.assessments m ON m.id=f.assessment_id WHERE m.id IS NULL;
 INSERT INTO fact_assessment_score
 SELECT a.student_key,m.id,a.offering_key,m.type,m.week_no,COALESCE(sc.marks_obtained,0)*100/m.max_marks,
 GREATEST(0,COALESCE(DATEDIFF(sc.submitted_at,m.due_date),0)),COALESCE(sc.status,'MISSING'),m.weight,
 CASE WHEN sc.submitted_at IS NULL THEN NULL ELSE GREATEST(m.week_no,FLOOR(DATEDIFF(DATE(sc.submitted_at),t.start_date)/7)+1) END
 FROM affected a JOIN dim_offering o USING(offering_key) JOIN dim_student s USING(student_key) JOIN dim_term t ON t.term_key=o.term_key
 JOIN spp.assessments m ON m.offering_id=o.offering_id LEFT JOIN spp.assessment_scores sc ON sc.assessment_id=m.id AND sc.student_id=s.student_id
 WHERE TRUE ON DUPLICATE KEY UPDATE score_pct=VALUES(score_pct),days_late=VALUES(days_late),status=VALUES(status),type=VALUES(type),week_no=VALUES(week_no),weight=VALUES(weight),available_week=VALUES(available_week);
 SET loaded=loaded+ROW_COUNT();
 DELETE f FROM fact_final_result f JOIN affected a ON a.offering_key=f.offering_key AND a.student_key=f.student_key JOIN dim_offering o ON o.offering_key=a.offering_key JOIN dim_student s ON s.student_key=a.student_key LEFT JOIN spp.final_results r ON r.offering_id=o.offering_id AND r.student_id=s.student_id WHERE r.student_id IS NULL;
 INSERT INTO fact_final_result
 SELECT a.student_key,a.offering_key,r.final_score,r.grade_points,r.final_score<cfg.at_risk_below
 FROM affected a JOIN dim_offering o USING(offering_key) JOIN dim_student s USING(student_key)
 JOIN spp.final_results r ON r.offering_id=o.offering_id AND r.student_id=s.student_id CROSS JOIN spp.settings cfg
 WHERE TRUE ON DUPLICATE KEY UPDATE final_score=VALUES(final_score),grade_points=VALUES(grade_points),at_risk_label=VALUES(at_risk_label);
 SET loaded=loaded+ROW_COUNT();
 INSERT INTO agg_offering_week(offering_key,week_no,avg_attendance_pct,avg_quiz_pct)
 SELECT f.offering_key,f.week_no,100*SUM(f.sessions_attended)/NULLIF(SUM(f.sessions_held),0),
 (SELECT AVG(q.score_pct) FROM fact_assessment_score q WHERE q.offering_key=f.offering_key AND q.week_no=f.week_no AND q.type='QUIZ')
 FROM fact_weekly_engagement f WHERE f.offering_key IN (SELECT offering_key FROM affected) GROUP BY f.offering_key,f.week_no
 ON DUPLICATE KEY UPDATE avg_attendance_pct=VALUES(avg_attendance_pct),avg_quiz_pct=VALUES(avg_quiz_pct);
 UPDATE etl_runs SET status='SUCCESS',finished_at=NOW(6),rows_loaded=loaded WHERE id=run_id;
 COMMIT;
 DROP TEMPORARY TABLE affected;
 DO RELEASE_LOCK('spp.etl');
END$$
DELIMITER ;
