package edu.spp.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import java.util.*;
import static java.util.Map.entry;

/** All SQL lives here. Named statements keep services readable and parameters bound. */
@Repository
public class DbRepository {
    private final JdbcTemplate jdbc;
    public DbRepository(JdbcTemplate jdbc) { this.jdbc=jdbc; }
    private static final Map<String,String> READ=Map.ofEntries(
        entry("userEmail","SELECT *,COALESCE(locked_until>UTC_TIMESTAMP(),FALSE) account_locked FROM users WHERE email=?"), entry("user","SELECT *,COALESCE(locked_until>UTC_TIMESTAMP(),FALSE) account_locked FROM users WHERE id=?"),
        entry("users","SELECT u.id,u.email,u.role,u.active,u.must_change_password,COALESCE(s.name,f.name,'Administrator') name,s.roll_no,s.batch_year,s.section,s.lateral_entry FROM users u LEFT JOIN students s ON s.user_id=u.id LEFT JOIN faculty f ON f.user_id=u.id ORDER BY u.id"),
        entry("subjects","SELECT * FROM subjects ORDER BY semester_no,code"),entry("edges","SELECT * FROM subject_prerequisites ORDER BY prereq_id,subject_id"),
        entry("terms","SELECT * FROM terms ORDER BY start_date DESC"),entry("term","SELECT * FROM terms WHERE id=?"),
        entry("offerings","SELECT o.*,s.name subject_name,s.code,s.semester_no,t.name term_name,t.status term_status,t.start_date,f.name faculty_name,(SELECT COUNT(*) FROM enrollments e WHERE e.offering_id=o.id) students FROM course_offerings o JOIN subjects s ON s.id=o.subject_id JOIN terms t ON t.id=o.term_id JOIN faculty f ON f.user_id=o.faculty_id ORDER BY t.start_date DESC,s.semester_no,s.code,o.section"),
        entry("offering","SELECT o.*,s.name subject_name,s.code,s.credits,t.start_date,t.weeks,t.status term_status FROM course_offerings o JOIN subjects s ON s.id=o.subject_id JOIN terms t ON t.id=o.term_id WHERE o.id=?"),
        entry("enrolled","SELECT student_id FROM enrollments WHERE offering_id=? AND student_id=?"),
        entry("roster","SELECT s.* FROM enrollments e JOIN students s ON s.user_id=e.student_id WHERE e.offering_id=? ORDER BY s.roll_no"),
        entry("sessions","SELECT * FROM class_sessions WHERE offering_id=? ORDER BY session_date"), entry("session","SELECT cs.*,t.start_date,t.weeks FROM class_sessions cs JOIN course_offerings o ON o.id=cs.offering_id JOIN terms t ON t.id=o.term_id WHERE cs.id=?"),
        entry("attendance","SELECT a.* FROM attendance a JOIN class_sessions cs ON cs.id=a.session_id WHERE cs.offering_id=?"),
        entry("assessments","SELECT * FROM assessments WHERE offering_id=? ORDER BY week_no,id"),entry("assessment","SELECT * FROM assessments WHERE id=?"),
        entry("scores","SELECT sc.* FROM assessment_scores sc JOIN assessments m ON m.id=sc.assessment_id WHERE m.offering_id=?"),
        entry("roll","SELECT s.user_id FROM students s JOIN enrollments e ON e.student_id=s.user_id WHERE e.offering_id=? AND s.roll_no=?"),
        entry("assessmentTitle","SELECT * FROM assessments WHERE offering_id=? AND title=?"),entry("sessionDate","SELECT * FROM class_sessions WHERE offering_id=? AND session_date=?"),
        entry("settings","SELECT * FROM settings WHERE id=1"),entry("scale","SELECT * FROM grade_scale ORDER BY min_score DESC"),
        entry("etlRuns","SELECT * FROM spp_dw.etl_runs ORDER BY id DESC LIMIT 30"),
        entry("dwOfferings","SELECT o.*,s.subject_id,t.term_id,t.start_date,t.status term_status FROM spp_dw.dim_offering o JOIN spp_dw.dim_subject s USING(subject_key) JOIN spp_dw.dim_term t USING(term_key) ORDER BY t.start_date,o.offering_key"),
        entry("dwStudents","SELECT * FROM spp_dw.dim_student"),
        entry("dwEnrollments","SELECT s.student_key,s.student_id,o.offering_key FROM enrollments e JOIN spp_dw.dim_student s ON s.student_id=e.student_id JOIN spp_dw.dim_offering o ON o.offering_id=e.offering_id"),
        entry("weeklyAll","SELECT * FROM spp_dw.fact_weekly_engagement ORDER BY week_no"),entry("scoresAll","SELECT * FROM spp_dw.fact_assessment_score ORDER BY week_no,assessment_id"),
        entry("resultsAll","SELECT r.*,s.student_id,sub.subject_id,o.term_key,t.start_date,sub.credits FROM spp_dw.fact_final_result r JOIN spp_dw.dim_student s USING(student_key) JOIN spp_dw.dim_offering o USING(offering_key) JOIN spp_dw.dim_subject sub USING(subject_key) JOIN spp_dw.dim_term t USING(term_key) WHERE t.status='COMPLETED' ORDER BY t.start_date"),
        entry("training","SELECT f.*,o.section,t.term_id,t.start_date term_start,r.final_score FROM spp_dw.fact_feature_snapshot f JOIN spp_dw.fact_final_result r USING(student_key,offering_key) JOIN spp_dw.dim_offering o USING(offering_key) JOIN spp_dw.dim_term t USING(term_key) WHERE t.status='COMPLETED'"),
        entry("latestPredictions","SELECT p.*,s.student_id,o.offering_id FROM (SELECT p.*,ROW_NUMBER() OVER(PARTITION BY student_key,offering_key ORDER BY checkpoint_week DESC,created_at DESC) rn FROM spp_dw.fact_prediction p WHERE p.checkpoint_week<=?) p JOIN spp_dw.dim_student s USING(student_key) JOIN spp_dw.dim_offering o USING(offering_key) WHERE p.rn=1"),
        entry("predictionHistory","SELECT p.*,s.student_id FROM spp_dw.fact_prediction p JOIN spp_dw.dim_student s USING(student_key) JOIN spp_dw.dim_offering o USING(offering_key) WHERE o.offering_id=? ORDER BY checkpoint_week,created_at"),
        entry("trends","SELECT a.* FROM spp_dw.agg_offering_week a JOIN spp_dw.dim_offering o USING(offering_key) WHERE o.offering_id=? ORDER BY week_no"),
        entry("studentOfferings","SELECT o.id FROM enrollments e JOIN course_offerings o ON o.id=e.offering_id JOIN terms t ON t.id=o.term_id WHERE e.student_id=? AND t.status='IN_PROGRESS' ORDER BY o.id"),
        entry("student","SELECT * FROM students WHERE user_id=?"),
        entry("alert","SELECT * FROM alerts WHERE id=?"),
        entry("facultyAlerts","SELECT a.*,s.roll_no,s.name student_name,sub.name subject_name FROM alerts a JOIN students s ON s.user_id=a.student_id JOIN course_offerings o ON o.id=a.offering_id JOIN subjects sub ON sub.id=o.subject_id WHERE (?=1 OR o.faculty_id=?) ORDER BY FIELD(a.status,'NEW','ACKNOWLEDGED','RESOLVED'),a.created_at DESC LIMIT 500"),
        entry("studentAlerts","SELECT a.*,sub.name subject_name FROM alerts a JOIN course_offerings o ON o.id=a.offering_id JOIN subjects sub ON sub.id=o.subject_id WHERE a.student_id=? ORDER BY a.created_at DESC LIMIT 100"),
        entry("analyticsPass","SELECT t.term_id,sub.subject_id,sub.code,o.section,AVG(r.final_score>=40)*100 pass_rate,AVG(r.final_score) avg_score,COUNT(*) students FROM spp_dw.fact_final_result r JOIN spp_dw.dim_offering o USING(offering_key) JOIN spp_dw.dim_term t USING(term_key) JOIN spp_dw.dim_subject sub USING(subject_key) WHERE t.status='COMPLETED' AND (?=0 OR t.term_id=?) GROUP BY t.term_id,sub.subject_id,sub.code,o.section"),
        entry("analyticsScatter","SELECT e.attendance_pct,r.final_score FROM spp_dw.v_student_subject_progress e JOIN spp_dw.fact_final_result r USING(student_key,offering_key) JOIN spp_dw.dim_offering o USING(offering_key) JOIN spp_dw.dim_term t USING(term_key) WHERE t.status='COMPLETED' AND (?=0 OR t.term_id=?) LIMIT 5000"),
        entry("audit","SELECT id,actor_user_id,action,entity,entity_key,old_value,new_value,created_at FROM audit_log WHERE created_at>=? AND created_at<=? AND (?=0 OR actor_user_id=?) ORDER BY id DESC LIMIT 500")
    );
    private static final Map<String,String> WRITE=Map.ofEntries(
        entry("actor","SET @app_user_id=?"),entry("bumpToken","UPDATE users SET token_version=token_version+1 WHERE id=?"),
        entry("loginFail","UPDATE users SET failed_attempts=failed_attempts+1,locked_until=CASE WHEN failed_attempts>=5 THEN DATE_ADD(UTC_TIMESTAMP(),INTERVAL 15 MINUTE) ELSE NULL END WHERE id=?"), entry("loginSuccess","UPDATE users SET failed_attempts=0,locked_until=NULL WHERE id=?"),
        entry("password","UPDATE users SET password_hash=?,must_change_password=0,token_version=token_version+1 WHERE id=?"),
        entry("createUser","INSERT INTO users(email,password_hash,role,must_change_password) VALUES(?,?,?,1)"),
        entry("updateUser","UPDATE users SET email=?,role=?,active=?,token_version=token_version+1 WHERE id=?"),
        entry("studentProfile","INSERT INTO students(user_id,roll_no,name,batch_year,section,lateral_entry) VALUES(?,?,?,?,?,?)"),
        entry("facultyProfile","INSERT INTO faculty(user_id,name) VALUES(?,?) ON DUPLICATE KEY UPDATE name=VALUES(name)"),
        entry("updateStudentName","UPDATE students SET name=? WHERE user_id=?"),
        entry("createSubject","INSERT INTO subjects(code,name,credits,semester_no) VALUES(?,?,?,?)"),
        entry("addEdge","INSERT INTO subject_prerequisites(prereq_id,subject_id) VALUES(?,?)"),entry("deleteEdge","DELETE FROM subject_prerequisites WHERE prereq_id=? AND subject_id=?"),
        entry("createTerm","INSERT INTO terms(name,start_date,status) VALUES(?,?,?)"),
        entry("createOffering","INSERT INTO course_offerings(subject_id,term_id,section,faculty_id) VALUES(?,?,?,?)"),
        entry("enroll","INSERT INTO enrollments(student_id,offering_id) VALUES(?,?)"),
        entry("session","INSERT INTO class_sessions(offering_id,session_date,week_no) VALUES(?,?,?)"),
        entry("attendance","INSERT INTO attendance(session_id,student_id,status) VALUES(?,?,?) ON DUPLICATE KEY UPDATE status=VALUES(status)"),
        entry("assessment","INSERT INTO assessments(offering_id,type,title,max_marks,weight,due_date,week_no) VALUES(?,?,?,?,?,?,?)"),
        entry("score","INSERT INTO assessment_scores(assessment_id,student_id,marks_obtained,submitted_at,status) VALUES(?,?,?,?,?) ON DUPLICATE KEY UPDATE marks_obtained=VALUES(marks_obtained),submitted_at=VALUES(submitted_at),status=VALUES(status)"),
        entry("missingScores","INSERT INTO assessment_scores(assessment_id,student_id,marks_obtained,status) SELECT m.id,e.student_id,0,'MISSING' FROM assessments m JOIN enrollments e ON e.offering_id=m.offering_id LEFT JOIN assessment_scores sc ON sc.assessment_id=m.id AND sc.student_id=e.student_id WHERE m.offering_id=? AND sc.student_id IS NULL"),
        entry("finalizeResults","INSERT INTO final_results(student_id,offering_id,final_score,grade,grade_points) SELECT x.student_id,?,x.score,g.grade,g.grade_points FROM (SELECT sc.student_id,ROUND(SUM(sc.marks_obtained/m.max_marks*m.weight),2) score FROM assessment_scores sc JOIN assessments m ON m.id=sc.assessment_id WHERE m.offering_id=? GROUP BY sc.student_id) x JOIN grade_scale g ON g.min_score=(SELECT MAX(g2.min_score) FROM grade_scale g2 WHERE g2.min_score<=x.score) ON DUPLICATE KEY UPDATE final_score=VALUES(final_score),grade=VALUES(grade),grade_points=VALUES(grade_points)"),
        entry("finalize","UPDATE course_offerings SET status='FINALIZED' WHERE id=?"),
        entry("ackAlert","UPDATE alerts SET status=?,note=?,acknowledged_by=? WHERE id=?"),
        entry("alert","INSERT INTO alerts(student_id,offering_id,type,severity,checkpoint_week,note,dedupe_key) VALUES(?,?,?,?,?,?,?) ON DUPLICATE KEY UPDATE dedupe_key=VALUES(dedupe_key)"),
        entry("settings","UPDATE settings SET at_risk_below=?,attendance_required=?,current_week_override=? WHERE id=1"),
        entry("dwGraph","UPDATE spp_dw.dim_subject SET descendant_count=?,depth=? WHERE subject_id=?"),
        entry("riskSummary","UPDATE spp_dw.agg_offering_week a JOIN spp_dw.v_offering_risk_summary r USING(offering_key) SET a.high_risk_count=r.high_risk_count,a.medium_risk_count=r.medium_risk_count WHERE a.week_no=r.checkpoint_week"),
        entry("riskLabels","UPDATE spp_dw.fact_final_result SET at_risk_label=(final_score<?)")
    );
    public List<Map<String,Object>> list(String name,Object...args) { return jdbc.queryForList(Objects.requireNonNull(READ.get(name),name),args); }
    public Map<String,Object> one(String name,Object...args) {
        var rows=list(name,args); return rows.isEmpty()?null:rows.getFirst();
    }
    public int write(String name,Object...args) { return jdbc.update(Objects.requireNonNull(WRITE.get(name),name),args); }
    public long lastId() { return jdbc.queryForObject("SELECT LAST_INSERT_ID()",Long.class); }
    public void etl() { jdbc.execute("CALL spp_dw.etl_refresh()"); }
    public void lockOffering(long id) { jdbc.queryForList("SELECT id FROM course_offerings WHERE id=? FOR UPDATE",id); }
    public void lockGraph() { jdbc.queryForList("SELECT id FROM subjects ORDER BY id FOR UPDATE"); }
    public void snapshot(long student,long offering,int checkpoint,int through,Map<String,Double> f) {
        var columns=new ArrayList<>(f.keySet());
        String sql="INSERT INTO spp_dw.fact_feature_snapshot(student_key,offering_key,checkpoint_week,feature_through_week,"+String.join(",",columns)+") VALUES("+String.join(",",Collections.nCopies(columns.size()+4,"?"))+") ON DUPLICATE KEY UPDATE feature_through_week=VALUES(feature_through_week),"+String.join(",",columns.stream().map(c->c+"=VALUES("+c+")").toList());
        var values=new ArrayList<Object>(List.of(student,offering,checkpoint,through)); columns.forEach(c->values.add(f.get(c))); jdbc.update(sql,values.toArray());
    }
    public void prediction(long student,long offering,int cp,String version,Map<String,Object> p,String factors) {
        jdbc.update("INSERT INTO spp_dw.fact_prediction(student_key,offering_key,checkpoint_week,model_version,predicted_score,score_low,score_high,risk_probability,risk_level,top_factors) VALUES(?,?,?,?,?,?,?,?,?,?) ON DUPLICATE KEY UPDATE predicted_score=VALUES(predicted_score),score_low=VALUES(score_low),score_high=VALUES(score_high),risk_probability=VALUES(risk_probability),risk_level=VALUES(risk_level),top_factors=VALUES(top_factors),created_at=CURRENT_TIMESTAMP(6)",student,offering,cp,version,p.get("predicted_score"),p.get("score_low"),p.get("score_high"),p.get("risk_probability"),p.get("risk_level"),factors);
    }
}
