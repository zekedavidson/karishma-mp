USE spp_dw;
CREATE OR REPLACE VIEW v_offering_risk_summary AS
SELECT offering_key,checkpoint_week,SUM(risk_level='HIGH') high_risk_count,SUM(risk_level='MEDIUM') medium_risk_count,SUM(risk_level='LOW') low_risk_count
FROM (SELECT p.*,ROW_NUMBER() OVER(PARTITION BY student_key,offering_key,checkpoint_week ORDER BY created_at DESC) rn FROM fact_prediction p) latest WHERE rn=1 GROUP BY offering_key,checkpoint_week;
CREATE OR REPLACE VIEW v_student_subject_progress AS
SELECT f.student_key,f.offering_key,SUM(sessions_attended)*100/NULLIF(SUM(sessions_held),0) attendance_pct,SUM(missing) missing_count
FROM fact_weekly_engagement f GROUP BY f.student_key,f.offering_key;
CREATE OR REPLACE VIEW v_subject_pass_rates AS
SELECT o.subject_key,o.term_key,o.section,COUNT(*) students,AVG(f.final_score>=40)*100 pass_rate,AVG(f.final_score) avg_score
FROM fact_final_result f JOIN dim_offering o USING(offering_key) GROUP BY o.subject_key,o.term_key,o.section;
