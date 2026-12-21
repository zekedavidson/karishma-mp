CREATE DATABASE IF NOT EXISTS spp_dw CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE spp_dw;
CREATE TABLE dim_student (
 student_key BIGINT PRIMARY KEY AUTO_INCREMENT, student_id BIGINT NOT NULL UNIQUE,
 roll_no VARCHAR(32) NOT NULL, batch_year INT NOT NULL, section VARCHAR(8) NOT NULL, lateral_entry BOOLEAN NOT NULL
) ENGINE=InnoDB;
CREATE TABLE dim_subject (
 subject_key BIGINT PRIMARY KEY AUTO_INCREMENT, subject_id BIGINT NOT NULL UNIQUE, code VARCHAR(20) NOT NULL,
 credits INT NOT NULL, semester_no INT NOT NULL, descendant_count INT NOT NULL DEFAULT 0, depth INT NOT NULL DEFAULT 0
) ENGINE=InnoDB;
CREATE TABLE dim_term (
 term_key BIGINT PRIMARY KEY AUTO_INCREMENT, term_id BIGINT NOT NULL UNIQUE,
 start_date DATE NOT NULL, status VARCHAR(20) NOT NULL
) ENGINE=InnoDB;
CREATE TABLE dim_offering (
 offering_key BIGINT PRIMARY KEY AUTO_INCREMENT, offering_id BIGINT NOT NULL UNIQUE,
 subject_key BIGINT NOT NULL, term_key BIGINT NOT NULL, section VARCHAR(8) NOT NULL, faculty_id BIGINT NOT NULL,
 FOREIGN KEY(subject_key) REFERENCES dim_subject(subject_key), FOREIGN KEY(term_key) REFERENCES dim_term(term_key)
) ENGINE=InnoDB;
CREATE TABLE fact_weekly_engagement (
 offering_key BIGINT NOT NULL, student_key BIGINT NOT NULL, week_no INT NOT NULL,
 sessions_held INT NOT NULL, sessions_attended INT NOT NULL, assignments_due INT NOT NULL,
 on_time INT NOT NULL, late INT NOT NULL, missing INT NOT NULL,
 PRIMARY KEY(offering_key,student_key,week_no), INDEX ix_weekly_student(student_key,offering_key,week_no),
 FOREIGN KEY(offering_key) REFERENCES dim_offering(offering_key), FOREIGN KEY(student_key) REFERENCES dim_student(student_key)
) ENGINE=InnoDB;
CREATE TABLE fact_assessment_score (
 student_key BIGINT NOT NULL, assessment_id BIGINT NOT NULL, offering_key BIGINT NOT NULL,
 type VARCHAR(20) NOT NULL, week_no INT NOT NULL, score_pct DOUBLE NOT NULL, days_late DOUBLE NOT NULL,
 status VARCHAR(20) NOT NULL, weight DOUBLE NOT NULL, available_week INT NULL,
 PRIMARY KEY(student_key,assessment_id), INDEX ix_fact_scores(offering_key,type,week_no),
 FOREIGN KEY(student_key) REFERENCES dim_student(student_key), FOREIGN KEY(offering_key) REFERENCES dim_offering(offering_key)
) ENGINE=InnoDB;
CREATE TABLE fact_final_result (
 student_key BIGINT NOT NULL, offering_key BIGINT NOT NULL, final_score DOUBLE NOT NULL,
 grade_points INT NOT NULL, at_risk_label BOOLEAN NOT NULL, PRIMARY KEY(student_key,offering_key),
 FOREIGN KEY(student_key) REFERENCES dim_student(student_key), FOREIGN KEY(offering_key) REFERENCES dim_offering(offering_key)
) ENGINE=InnoDB;
CREATE TABLE fact_feature_snapshot (
 student_key BIGINT NOT NULL, offering_key BIGINT NOT NULL, checkpoint_week INT NOT NULL,
 attendance_pct DOUBLE NULL, attendance_trend DOUBLE NULL, quiz_avg_pct DOUBLE NULL, quiz_slope DOUBLE NULL,
 quiz_std DOUBLE NULL, assignment_avg_pct DOUBLE NULL, on_time_rate DOUBLE NULL, avg_days_late DOUBLE NULL,
 missing_count DOUBLE NULL, midterm_pct DOUBLE NULL, has_prereqs DOUBLE NULL, prereq_direct_avg_gp DOUBLE NULL,
 prereq_min_gp DOUBLE NULL, prereq_weighted_gp DOUBLE NULL, prereq_missing DOUBLE NULL, prior_cgpa DOUBLE NULL,
 subject_difficulty DOUBLE NULL, feature_through_week INT NOT NULL,
 PRIMARY KEY(student_key,offering_key,checkpoint_week), FOREIGN KEY(student_key) REFERENCES dim_student(student_key), FOREIGN KEY(offering_key) REFERENCES dim_offering(offering_key)
) ENGINE=InnoDB;
CREATE TABLE fact_prediction (
 student_key BIGINT NOT NULL, offering_key BIGINT NOT NULL, checkpoint_week INT NOT NULL,
 model_version VARCHAR(80) NOT NULL, predicted_score DOUBLE NOT NULL, score_low DOUBLE NOT NULL,
 score_high DOUBLE NOT NULL, risk_probability DOUBLE NOT NULL, risk_level VARCHAR(10) NOT NULL,
 top_factors JSON NOT NULL, created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 PRIMARY KEY(student_key,offering_key,checkpoint_week,model_version), INDEX ix_prediction_risk(offering_key,checkpoint_week,risk_level),
 FOREIGN KEY(student_key) REFERENCES dim_student(student_key), FOREIGN KEY(offering_key) REFERENCES dim_offering(offering_key)
) ENGINE=InnoDB;
CREATE TABLE agg_offering_week (
 offering_key BIGINT NOT NULL, week_no INT NOT NULL, avg_attendance_pct DOUBLE NULL, avg_quiz_pct DOUBLE NULL,
 high_risk_count INT NOT NULL DEFAULT 0, medium_risk_count INT NOT NULL DEFAULT 0,
 PRIMARY KEY(offering_key,week_no), FOREIGN KEY(offering_key) REFERENCES dim_offering(offering_key)
) ENGINE=InnoDB;
CREATE TABLE etl_runs (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, started_at DATETIME(6) NOT NULL, finished_at DATETIME(6),
 watermark DATETIME(6) NOT NULL, rows_loaded INT NOT NULL DEFAULT 0,
 status ENUM('RUNNING','SUCCESS','FAILED') NOT NULL, message VARCHAR(255) NULL
) ENGINE=InnoDB;
