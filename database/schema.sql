CREATE DATABASE IF NOT EXISTS spp CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE spp;
CREATE TABLE users (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, email VARCHAR(190) NOT NULL UNIQUE,
 password_hash VARCHAR(100) NOT NULL, role ENUM('ADMIN','FACULTY','STUDENT') NOT NULL,
 must_change_password BOOLEAN NOT NULL DEFAULT TRUE, failed_attempts INT NOT NULL DEFAULT 0,
 locked_until DATETIME NULL, token_version INT NOT NULL DEFAULT 0, active BOOLEAN NOT NULL DEFAULT TRUE,
 created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
) ENGINE=InnoDB;
CREATE TABLE students (
 user_id BIGINT PRIMARY KEY, roll_no VARCHAR(32) NOT NULL UNIQUE, name VARCHAR(120) NOT NULL,
 batch_year INT NOT NULL, section VARCHAR(8) NOT NULL, lateral_entry BOOLEAN NOT NULL DEFAULT FALSE,
 FOREIGN KEY(user_id) REFERENCES users(id)
) ENGINE=InnoDB;
CREATE TABLE faculty (user_id BIGINT PRIMARY KEY, name VARCHAR(120) NOT NULL, FOREIGN KEY(user_id) REFERENCES users(id)) ENGINE=InnoDB;
CREATE TABLE terms (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, name VARCHAR(80) NOT NULL UNIQUE, start_date DATE NOT NULL,
 weeks INT NOT NULL DEFAULT 16 CHECK(weeks=16), status ENUM('PLANNED','IN_PROGRESS','COMPLETED') NOT NULL
) ENGINE=InnoDB;
CREATE TABLE subjects (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, code VARCHAR(20) NOT NULL UNIQUE, name VARCHAR(120) NOT NULL,
 credits INT NOT NULL CHECK(credits BETWEEN 1 AND 10), semester_no INT NOT NULL CHECK(semester_no BETWEEN 1 AND 3)
) ENGINE=InnoDB;
CREATE TABLE subject_prerequisites (
 prereq_id BIGINT NOT NULL, subject_id BIGINT NOT NULL, PRIMARY KEY(prereq_id,subject_id),
 CHECK(prereq_id<>subject_id), FOREIGN KEY(prereq_id) REFERENCES subjects(id), FOREIGN KEY(subject_id) REFERENCES subjects(id)
) ENGINE=InnoDB;
CREATE TABLE course_offerings (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, subject_id BIGINT NOT NULL, term_id BIGINT NOT NULL,
 section VARCHAR(8) NOT NULL, faculty_id BIGINT NOT NULL, status ENUM('OPEN','FINALIZED') NOT NULL DEFAULT 'OPEN',
 UNIQUE(subject_id,term_id,section), FOREIGN KEY(subject_id) REFERENCES subjects(id), FOREIGN KEY(term_id) REFERENCES terms(id), FOREIGN KEY(faculty_id) REFERENCES faculty(user_id)
) ENGINE=InnoDB;
CREATE TABLE enrollments (
 student_id BIGINT NOT NULL, offering_id BIGINT NOT NULL, PRIMARY KEY(student_id,offering_id),
 FOREIGN KEY(student_id) REFERENCES students(user_id), FOREIGN KEY(offering_id) REFERENCES course_offerings(id)
) ENGINE=InnoDB;
CREATE TABLE class_sessions (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, offering_id BIGINT NOT NULL, session_date DATE NOT NULL,
 week_no INT NOT NULL CHECK(week_no BETWEEN 1 AND 16), UNIQUE(offering_id,session_date),
 INDEX ix_sessions_offering_week(offering_id,week_no), FOREIGN KEY(offering_id) REFERENCES course_offerings(id)
) ENGINE=InnoDB;
CREATE TABLE attendance (
 session_id BIGINT NOT NULL, student_id BIGINT NOT NULL, status ENUM('PRESENT','ABSENT','LATE','EXCUSED') NOT NULL,
 updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
 PRIMARY KEY(session_id,student_id), INDEX ix_attendance_student(student_id,session_id), INDEX ix_attendance_updated(updated_at),
 FOREIGN KEY(session_id) REFERENCES class_sessions(id), FOREIGN KEY(student_id) REFERENCES students(user_id)
) ENGINE=InnoDB;
CREATE TABLE assessments (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, offering_id BIGINT NOT NULL, type ENUM('QUIZ','ASSIGNMENT','MIDTERM','END_SEM') NOT NULL,
 title VARCHAR(100) NOT NULL, max_marks DECIMAL(7,2) NOT NULL CHECK(max_marks>0),
 weight DECIMAL(6,3) NOT NULL CHECK(weight>0 AND weight<=100), due_date DATE NOT NULL,
 week_no INT NOT NULL CHECK(week_no BETWEEN 1 AND 16), UNIQUE(offering_id,title),
 FOREIGN KEY(offering_id) REFERENCES course_offerings(id)
) ENGINE=InnoDB;
CREATE TABLE assessment_scores (
 assessment_id BIGINT NOT NULL, student_id BIGINT NOT NULL, marks_obtained DECIMAL(7,2) NOT NULL CHECK(marks_obtained>=0),
 submitted_at DATETIME NULL, status ENUM('SUBMITTED','LATE','MISSING') NOT NULL,
 updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
 PRIMARY KEY(assessment_id,student_id), INDEX ix_scores_student(student_id,assessment_id), INDEX ix_scores_updated(updated_at),
 FOREIGN KEY(assessment_id) REFERENCES assessments(id), FOREIGN KEY(student_id) REFERENCES students(user_id)
) ENGINE=InnoDB;
CREATE TABLE final_results (
 student_id BIGINT NOT NULL, offering_id BIGINT NOT NULL, final_score DECIMAL(6,2) NOT NULL CHECK(final_score BETWEEN 0 AND 100),
 grade VARCHAR(2) NOT NULL, grade_points INT NOT NULL CHECK(grade_points BETWEEN 0 AND 10),
 updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
 PRIMARY KEY(student_id,offering_id), INDEX ix_results_updated(updated_at),
 FOREIGN KEY(student_id) REFERENCES students(user_id), FOREIGN KEY(offering_id) REFERENCES course_offerings(id)
) ENGINE=InnoDB;
CREATE TABLE grade_scale (
 grade VARCHAR(2) PRIMARY KEY, min_score DECIMAL(6,2) NOT NULL UNIQUE, grade_points INT NOT NULL,
 CHECK(min_score BETWEEN 0 AND 100), CHECK(grade_points BETWEEN 0 AND 10)
) ENGINE=InnoDB;
CREATE TABLE settings (
 id INT PRIMARY KEY CHECK(id=1), at_risk_below DECIMAL(5,2) NOT NULL DEFAULT 50 CHECK(at_risk_below BETWEEN 1 AND 100),
 attendance_required DECIMAL(5,2) NOT NULL DEFAULT 75 CHECK(attendance_required>0 AND attendance_required<100),
 current_week_override INT NULL CHECK(current_week_override BETWEEN 0 AND 16)
) ENGINE=InnoDB;
CREATE TABLE alerts (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, student_id BIGINT NOT NULL, offering_id BIGINT NOT NULL,
 type VARCHAR(40) NOT NULL, severity ENUM('LOW','MEDIUM','HIGH') NOT NULL, checkpoint_week INT NOT NULL,
 status ENUM('NEW','ACKNOWLEDGED','RESOLVED') NOT NULL DEFAULT 'NEW', note VARCHAR(1000),
 acknowledged_by BIGINT NULL, dedupe_key VARCHAR(160) NOT NULL UNIQUE, created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 FOREIGN KEY(student_id) REFERENCES students(user_id), FOREIGN KEY(offering_id) REFERENCES course_offerings(id), FOREIGN KEY(acknowledged_by) REFERENCES users(id),
 INDEX ix_alerts_offering(offering_id,status)
) ENGINE=InnoDB;
CREATE TABLE audit_log (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, actor_user_id BIGINT NULL, action VARCHAR(20) NOT NULL,
 entity VARCHAR(40) NOT NULL, entity_key VARCHAR(100) NOT NULL, old_value JSON NULL, new_value JSON NULL,
 created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6), INDEX ix_audit_time(created_at),
 FOREIGN KEY(actor_user_id) REFERENCES users(id)
) ENGINE=InnoDB;
-- Delete auditing requires tombstones so incremental ETL can remove vanished rows.
CREATE TABLE etl_changes (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, offering_id BIGINT NOT NULL, student_id BIGINT NOT NULL,
 changed_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6), INDEX ix_changes_time(changed_at)
) ENGINE=InnoDB;
