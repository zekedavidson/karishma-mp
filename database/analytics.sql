USE spp_dw;
SELECT term_key,subject_key,section,AVG(f.final_score>=40)*100 pass_rate FROM fact_final_result f JOIN dim_offering o USING(offering_key) GROUP BY term_key,subject_key,section WITH ROLLUP;
SELECT offering_key,week_no,AVG(avg_attendance_pct) OVER(PARTITION BY offering_key ORDER BY week_no ROWS BETWEEN 2 PRECEDING AND CURRENT ROW) moving_attendance FROM agg_offering_week;
SELECT student_key,offering_key,checkpoint_week,DENSE_RANK() OVER(PARTITION BY offering_key,checkpoint_week,model_version ORDER BY predicted_score DESC) score_rank FROM fact_prediction;
SELECT checkpoint_week,SUM(risk_level='HIGH') needs_attention FROM fact_prediction GROUP BY checkpoint_week;
-- Parameterize :start_date in application queries; earlier terms only.
SELECT o.subject_key,AVG(f.final_score) subject_difficulty FROM fact_final_result f JOIN dim_offering o USING(offering_key) JOIN dim_term t USING(term_key) WHERE t.start_date<'2026-07-06' GROUP BY o.subject_key;
SELECT p.student_key,p.offering_key,p.attendance_pct,f.final_score FROM v_student_subject_progress p JOIN fact_final_result f USING(student_key,offering_key);
