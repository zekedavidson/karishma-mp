"""Generate the repetitive, fully explicit MySQL triggers committed in database/triggers.sql."""
from pathlib import Path

parts = ['USE spp;\nDELIMITER $$\n']
tables = {
    'attendance': ('session_id', 'class_sessions', ['session_id', 'student_id', 'status']),
    'assessment_scores': ('assessment_id', 'assessments', ['assessment_id', 'student_id', 'marks_obtained', 'submitted_at', 'status']),
    'final_results': ('offering_id', None, ['student_id', 'offering_id', 'final_score', 'grade', 'grade_points'])}
for table, (fk, parent, fields) in tables.items():
    def offering(alias):
        return f'(SELECT offering_id FROM {parent} WHERE id={alias}.{fk})' if parent else f'{alias}.offering_id'
    def obj(alias):
        return 'JSON_OBJECT(' + ','.join(f"'{f}',{alias}.{f}" for f in fields) + ')'
    if parent:
        for event in ('INSERT', 'UPDATE', 'DELETE'):
            alias = 'OLD' if event == 'DELETE' else 'NEW'
            validation = ''
            if event != 'DELETE':
                validation = f"IF NOT EXISTS(SELECT 1 FROM enrollments WHERE student_id=NEW.student_id AND offering_id={offering('NEW')}) THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Student is not enrolled'; END IF;\n"
                if table == 'assessment_scores':
                    validation += "IF NEW.marks_obtained > (SELECT max_marks FROM assessments WHERE id=NEW.assessment_id) THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Marks exceed maximum'; END IF;\n"
            parts.append(f"CREATE TRIGGER {table}_before_{event.lower()} BEFORE {event} ON {table} FOR EACH ROW\nBEGIN\nIF (SELECT status FROM course_offerings WHERE id={offering(alias)})='FINALIZED' THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Offering is finalized'; END IF;\n{validation}END$$\n")
    for event in ('INSERT', 'UPDATE', 'DELETE'):
        alias = 'OLD' if event == 'DELETE' else 'NEW'
        old = obj('OLD') if event != 'INSERT' else 'NULL'
        new = obj('NEW') if event != 'DELETE' else 'NULL'
        parts.append(f"CREATE TRIGGER {table}_after_{event.lower()} AFTER {event} ON {table} FOR EACH ROW\nBEGIN\nINSERT INTO audit_log(actor_user_id,action,entity,entity_key,old_value,new_value) VALUES(@app_user_id,'{event}','{table}',CONCAT({alias}.student_id,':',{alias}.{fk}),{old},{new});\nINSERT INTO etl_changes(offering_id,student_id) VALUES({offering(alias)},{alias}.student_id);\nEND$$\n")
for table in ('class_sessions', 'assessments'):
    for event in ('INSERT', 'UPDATE', 'DELETE'):
        alias = 'OLD' if event == 'DELETE' else 'NEW'
        parts.append(f"CREATE TRIGGER {table}_change_{event.lower()} AFTER {event} ON {table} FOR EACH ROW\nINSERT INTO etl_changes(offering_id,student_id) SELECT {alias}.offering_id,student_id FROM enrollments WHERE offering_id={alias}.offering_id$$\n")
parts.append('DELIMITER ;\n')
Path(__file__).resolve().parents[1].joinpath('database/triggers.sql').write_text('\n'.join(parts), encoding='utf-8')
