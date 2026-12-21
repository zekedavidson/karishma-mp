USE spp;
DELIMITER $$

CREATE TRIGGER attendance_before_insert BEFORE INSERT ON attendance FOR EACH ROW
BEGIN
IF (SELECT status FROM course_offerings WHERE id=(SELECT offering_id FROM class_sessions WHERE id=NEW.session_id))='FINALIZED' THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Offering is finalized'; END IF;
IF NOT EXISTS(SELECT 1 FROM enrollments WHERE student_id=NEW.student_id AND offering_id=(SELECT offering_id FROM class_sessions WHERE id=NEW.session_id)) THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Student is not enrolled'; END IF;
END$$

CREATE TRIGGER attendance_before_update BEFORE UPDATE ON attendance FOR EACH ROW
BEGIN
IF (SELECT status FROM course_offerings WHERE id=(SELECT offering_id FROM class_sessions WHERE id=NEW.session_id))='FINALIZED' THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Offering is finalized'; END IF;
IF NOT EXISTS(SELECT 1 FROM enrollments WHERE student_id=NEW.student_id AND offering_id=(SELECT offering_id FROM class_sessions WHERE id=NEW.session_id)) THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Student is not enrolled'; END IF;
END$$

CREATE TRIGGER attendance_before_delete BEFORE DELETE ON attendance FOR EACH ROW
BEGIN
IF (SELECT status FROM course_offerings WHERE id=(SELECT offering_id FROM class_sessions WHERE id=OLD.session_id))='FINALIZED' THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Offering is finalized'; END IF;
END$$

CREATE TRIGGER attendance_after_insert AFTER INSERT ON attendance FOR EACH ROW
BEGIN
INSERT INTO audit_log(actor_user_id,action,entity,entity_key,old_value,new_value) VALUES(@app_user_id,'INSERT','attendance',CONCAT(NEW.student_id,':',NEW.session_id),NULL,JSON_OBJECT('session_id',NEW.session_id,'student_id',NEW.student_id,'status',NEW.status));
INSERT INTO etl_changes(offering_id,student_id) VALUES((SELECT offering_id FROM class_sessions WHERE id=NEW.session_id),NEW.student_id);
END$$

CREATE TRIGGER attendance_after_update AFTER UPDATE ON attendance FOR EACH ROW
BEGIN
INSERT INTO audit_log(actor_user_id,action,entity,entity_key,old_value,new_value) VALUES(@app_user_id,'UPDATE','attendance',CONCAT(NEW.student_id,':',NEW.session_id),JSON_OBJECT('session_id',OLD.session_id,'student_id',OLD.student_id,'status',OLD.status),JSON_OBJECT('session_id',NEW.session_id,'student_id',NEW.student_id,'status',NEW.status));
INSERT INTO etl_changes(offering_id,student_id) VALUES((SELECT offering_id FROM class_sessions WHERE id=NEW.session_id),NEW.student_id);
END$$

CREATE TRIGGER attendance_after_delete AFTER DELETE ON attendance FOR EACH ROW
BEGIN
INSERT INTO audit_log(actor_user_id,action,entity,entity_key,old_value,new_value) VALUES(@app_user_id,'DELETE','attendance',CONCAT(OLD.student_id,':',OLD.session_id),JSON_OBJECT('session_id',OLD.session_id,'student_id',OLD.student_id,'status',OLD.status),NULL);
INSERT INTO etl_changes(offering_id,student_id) VALUES((SELECT offering_id FROM class_sessions WHERE id=OLD.session_id),OLD.student_id);
END$$

CREATE TRIGGER assessment_scores_before_insert BEFORE INSERT ON assessment_scores FOR EACH ROW
BEGIN
IF (SELECT status FROM course_offerings WHERE id=(SELECT offering_id FROM assessments WHERE id=NEW.assessment_id))='FINALIZED' THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Offering is finalized'; END IF;
IF NOT EXISTS(SELECT 1 FROM enrollments WHERE student_id=NEW.student_id AND offering_id=(SELECT offering_id FROM assessments WHERE id=NEW.assessment_id)) THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Student is not enrolled'; END IF;
IF NEW.marks_obtained > (SELECT max_marks FROM assessments WHERE id=NEW.assessment_id) THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Marks exceed maximum'; END IF;
END$$

CREATE TRIGGER assessment_scores_before_update BEFORE UPDATE ON assessment_scores FOR EACH ROW
BEGIN
IF (SELECT status FROM course_offerings WHERE id=(SELECT offering_id FROM assessments WHERE id=NEW.assessment_id))='FINALIZED' THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Offering is finalized'; END IF;
IF NOT EXISTS(SELECT 1 FROM enrollments WHERE student_id=NEW.student_id AND offering_id=(SELECT offering_id FROM assessments WHERE id=NEW.assessment_id)) THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Student is not enrolled'; END IF;
IF NEW.marks_obtained > (SELECT max_marks FROM assessments WHERE id=NEW.assessment_id) THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Marks exceed maximum'; END IF;
END$$

CREATE TRIGGER assessment_scores_before_delete BEFORE DELETE ON assessment_scores FOR EACH ROW
BEGIN
IF (SELECT status FROM course_offerings WHERE id=(SELECT offering_id FROM assessments WHERE id=OLD.assessment_id))='FINALIZED' THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Offering is finalized'; END IF;
END$$

CREATE TRIGGER assessment_scores_after_insert AFTER INSERT ON assessment_scores FOR EACH ROW
BEGIN
INSERT INTO audit_log(actor_user_id,action,entity,entity_key,old_value,new_value) VALUES(@app_user_id,'INSERT','assessment_scores',CONCAT(NEW.student_id,':',NEW.assessment_id),NULL,JSON_OBJECT('assessment_id',NEW.assessment_id,'student_id',NEW.student_id,'marks_obtained',NEW.marks_obtained,'submitted_at',NEW.submitted_at,'status',NEW.status));
INSERT INTO etl_changes(offering_id,student_id) VALUES((SELECT offering_id FROM assessments WHERE id=NEW.assessment_id),NEW.student_id);
END$$

CREATE TRIGGER assessment_scores_after_update AFTER UPDATE ON assessment_scores FOR EACH ROW
BEGIN
INSERT INTO audit_log(actor_user_id,action,entity,entity_key,old_value,new_value) VALUES(@app_user_id,'UPDATE','assessment_scores',CONCAT(NEW.student_id,':',NEW.assessment_id),JSON_OBJECT('assessment_id',OLD.assessment_id,'student_id',OLD.student_id,'marks_obtained',OLD.marks_obtained,'submitted_at',OLD.submitted_at,'status',OLD.status),JSON_OBJECT('assessment_id',NEW.assessment_id,'student_id',NEW.student_id,'marks_obtained',NEW.marks_obtained,'submitted_at',NEW.submitted_at,'status',NEW.status));
INSERT INTO etl_changes(offering_id,student_id) VALUES((SELECT offering_id FROM assessments WHERE id=NEW.assessment_id),NEW.student_id);
END$$

CREATE TRIGGER assessment_scores_after_delete AFTER DELETE ON assessment_scores FOR EACH ROW
BEGIN
INSERT INTO audit_log(actor_user_id,action,entity,entity_key,old_value,new_value) VALUES(@app_user_id,'DELETE','assessment_scores',CONCAT(OLD.student_id,':',OLD.assessment_id),JSON_OBJECT('assessment_id',OLD.assessment_id,'student_id',OLD.student_id,'marks_obtained',OLD.marks_obtained,'submitted_at',OLD.submitted_at,'status',OLD.status),NULL);
INSERT INTO etl_changes(offering_id,student_id) VALUES((SELECT offering_id FROM assessments WHERE id=OLD.assessment_id),OLD.student_id);
END$$

CREATE TRIGGER final_results_after_insert AFTER INSERT ON final_results FOR EACH ROW
BEGIN
INSERT INTO audit_log(actor_user_id,action,entity,entity_key,old_value,new_value) VALUES(@app_user_id,'INSERT','final_results',CONCAT(NEW.student_id,':',NEW.offering_id),NULL,JSON_OBJECT('student_id',NEW.student_id,'offering_id',NEW.offering_id,'final_score',NEW.final_score,'grade',NEW.grade,'grade_points',NEW.grade_points));
INSERT INTO etl_changes(offering_id,student_id) VALUES(NEW.offering_id,NEW.student_id);
END$$

CREATE TRIGGER final_results_after_update AFTER UPDATE ON final_results FOR EACH ROW
BEGIN
INSERT INTO audit_log(actor_user_id,action,entity,entity_key,old_value,new_value) VALUES(@app_user_id,'UPDATE','final_results',CONCAT(NEW.student_id,':',NEW.offering_id),JSON_OBJECT('student_id',OLD.student_id,'offering_id',OLD.offering_id,'final_score',OLD.final_score,'grade',OLD.grade,'grade_points',OLD.grade_points),JSON_OBJECT('student_id',NEW.student_id,'offering_id',NEW.offering_id,'final_score',NEW.final_score,'grade',NEW.grade,'grade_points',NEW.grade_points));
INSERT INTO etl_changes(offering_id,student_id) VALUES(NEW.offering_id,NEW.student_id);
END$$

CREATE TRIGGER final_results_after_delete AFTER DELETE ON final_results FOR EACH ROW
BEGIN
INSERT INTO audit_log(actor_user_id,action,entity,entity_key,old_value,new_value) VALUES(@app_user_id,'DELETE','final_results',CONCAT(OLD.student_id,':',OLD.offering_id),JSON_OBJECT('student_id',OLD.student_id,'offering_id',OLD.offering_id,'final_score',OLD.final_score,'grade',OLD.grade,'grade_points',OLD.grade_points),NULL);
INSERT INTO etl_changes(offering_id,student_id) VALUES(OLD.offering_id,OLD.student_id);
END$$

CREATE TRIGGER class_sessions_change_insert AFTER INSERT ON class_sessions FOR EACH ROW
INSERT INTO etl_changes(offering_id,student_id) SELECT NEW.offering_id,student_id FROM enrollments WHERE offering_id=NEW.offering_id$$

CREATE TRIGGER class_sessions_change_update AFTER UPDATE ON class_sessions FOR EACH ROW
INSERT INTO etl_changes(offering_id,student_id) SELECT NEW.offering_id,student_id FROM enrollments WHERE offering_id=NEW.offering_id$$

CREATE TRIGGER class_sessions_change_delete AFTER DELETE ON class_sessions FOR EACH ROW
INSERT INTO etl_changes(offering_id,student_id) SELECT OLD.offering_id,student_id FROM enrollments WHERE offering_id=OLD.offering_id$$

CREATE TRIGGER assessments_change_insert AFTER INSERT ON assessments FOR EACH ROW
INSERT INTO etl_changes(offering_id,student_id) SELECT NEW.offering_id,student_id FROM enrollments WHERE offering_id=NEW.offering_id$$

CREATE TRIGGER assessments_change_update AFTER UPDATE ON assessments FOR EACH ROW
INSERT INTO etl_changes(offering_id,student_id) SELECT NEW.offering_id,student_id FROM enrollments WHERE offering_id=NEW.offering_id$$

CREATE TRIGGER assessments_change_delete AFTER DELETE ON assessments FOR EACH ROW
INSERT INTO etl_changes(offering_id,student_id) SELECT OLD.offering_id,student_id FROM enrollments WHERE offering_id=OLD.offering_id$$

DELIMITER ;
