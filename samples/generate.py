"""Reproducible fake academic records. No real people; run from any directory."""
import argparse
import csv
import os
import random
from collections import defaultdict
from datetime import date, datetime, timedelta
from pathlib import Path
import bcrypt
from dotenv import load_dotenv
from faker import Faker

ROOT = Path(__file__).resolve().parents[1]
load_dotenv(ROOT / '.env')
SUBJECTS = [
    ('CS101', 'C Programming', 1), ('MA101', 'Discrete Mathematics', 1),
    ('CS102', 'DBMS', 1), ('MA102', 'Mathematical Foundations', 1),
    ('CS103', 'Computer Organization', 1), ('CS201', 'Data Structures', 2),
    ('CS202', 'OOP with Java', 2), ('CS203', 'Operating Systems', 2),
    ('CS204', 'Computer Networks', 2), ('MA201', 'Probability & Statistics', 2),
    ('CS301', 'Algorithms', 3), ('CS302', 'ADBMS', 3), ('CS303', 'Machine Learning', 3),
    ('CS304', 'Network Security & Cryptography', 3), ('CS305', 'Software Engineering', 3)]
PREREQS = {6: [1, 2], 7: [1], 8: [5, 1], 9: [5], 10: [4],
           11: [6, 2], 12: [3, 6], 13: [10, 6], 14: [9, 2], 15: [7]}
GRADES = [(90, 'O', 10), (80, 'A+', 9), (70, 'A', 8), (60, 'B+', 7),
          (55, 'B', 6), (50, 'C', 5), (40, 'P', 4), (0, 'F', 0)]


def sql_value(v):
    if v is None:
        return 'NULL'
    if isinstance(v, (int, float)):
        return str(v)
    return "'" + str(v).replace('\\', '\\\\').replace("'", "''") + "'"


class Writer:
    def __init__(self, path):
        self.file = path.open('w', encoding='utf-8', newline='\n')
        self.file.write('USE spp;\nSET @app_user_id = NULL;\n')
        self.buffers = defaultdict(list)
        self.counts = defaultdict(int)

    def add(self, table, columns, row):
        key = (table, columns)
        self.buffers[key].append('(' + ','.join(map(sql_value, row)) + ')')
        self.counts[table] += 1
        if len(self.buffers[key]) >= 500:
            self.flush(key)

    def flush(self, key=None):
        for k in ([key] if key else list(self.buffers)):
            rows = self.buffers[k]
            if rows:
                self.file.write(f'INSERT INTO {k[0]} ({k[1]}) VALUES\n' + ',\n'.join(rows) + ';\n')
                rows.clear()

    def close(self):
        self.flush()
        self.file.close()


def generate(batches=6, out=None):
    if batches < 6:
        raise ValueError('At least 6 batches are required for four completed cohorts per subject')
    out = Path(out or ROOT / 'samples')
    out.mkdir(parents=True, exist_ok=True)
    rng = random.Random(42)
    fake = Faker('en_IN'); fake.seed_instance(42)
    password = os.getenv('DEMO_PASSWORD', 'AcademicDemo42!')
    # One cost-12 hash is shared by intentionally identical demo passwords.
    hashed = bcrypt.hashpw(password.encode(), bcrypt.gensalt(rounds=12)).decode()
    w = Writer(out / 'seed_generated.sql')
    w.file.write('SET FOREIGN_KEY_CHECKS=0;\n')
    def user(uid, email, role, must_change=0):
        w.add('users', 'id,email,password_hash,role,must_change_password', (uid, email, hashed, role, must_change))
    user(1, 'admin@spp.local', 'ADMIN')
    for i in range(8):
        user(i + 2, f'faculty{i+1}@spp.local', 'FACULTY')
        w.add('faculty', 'user_id,name', (i + 2, fake.name()))
    people = {}
    start_year = 2027 - batches
    for b in range(batches):
        year = start_year + b
        people[year] = []
        for n in range(60):
            uid = 100 + b * 60 + n
            roll = f'{year}CS{n+1:03}'
            user(uid, f'{roll.lower()}@spp.local', 'STUDENT')
            lateral = int(n in (58, 59))
            section = 'A' if n < 30 else 'B'
            w.add('students', 'user_id,roll_no,name,batch_year,section,lateral_entry',
                  (uid, roll, fake.name(), year, section, lateral))
            # Six low-baseline students + three explicit low-score/decline cases ~= 15%.
            ability = rng.gauss(35 if n < 6 else 73, 5)
            people[year].append(dict(id=uid, roll=roll, section=section, lateral=lateral,
                ability=ability, habit=rng.uniform(.80, .98), consistency=rng.uniform(2, 7), index=n))
    for sid, (code, name, semester) in enumerate(SUBJECTS, 1):
        w.add('subjects', 'id,code,name,credits,semester_no', (sid, code, name, 4, semester))
    for sid, pre in PREREQS.items():
        for p in pre:
            w.add('subject_prerequisites', 'prereq_id,subject_id', (p, sid))
    terms = []
    tid = 0
    for year in range(start_year, 2027):
        for odd in ([True] if year == start_year else [False, True]):
            tid += 1
            current = year == 2026 and odd
            start = date(year, 7 if odd else 1, 6)
            w.add('terms', 'id,name,start_date,weeks,status', (tid, f'{year} · {"Jul–Nov" if odd else "Jan–May"}', start, 16, 'IN_PROGRESS' if current else 'COMPLETED'))
            terms.append((tid, year, odd, start, current))
    w.flush()
    offering_id = session_id = assessment_id = 0
    grade_history = {}
    attendance_import, scores_import, edges = [], [], []
    difficulties = {sid: rng.uniform(-5, 5) for sid in range(1, 16)}
    for tid, year, odd, start, current in terms:
        for sem in ([1, 3] if odd else [2]):
            batch = year if sem == 1 else year - 1
            if batch not in people:
                continue
            for sid, (_, _, subject_sem) in enumerate(SUBJECTS, 1):
                if subject_sem != sem:
                    continue
                for section in ('A', 'B'):
                    offering_id += 1
                    oid = offering_id
                    w.add('course_offerings', 'id,subject_id,term_id,section,faculty_id,status',
                          (oid, sid, tid, section, 2 + (sid - 1) % 8, 'OPEN' if current else 'FINALIZED'))
                    enrolled = [s for s in people[batch] if s['section'] == section and not (sem == 1 and s['lateral'])]
                    for s in enrolled:
                        w.add('enrollments', 'student_id,offering_id', (s['id'], oid))
                    max_week = 8 if current else 16
                    for week in range(1, max_week + 1):
                        for day in (0, 2, 4):
                            session_id += 1
                            dt = start + timedelta(weeks=week-1, days=day)
                            w.add('class_sessions', 'id,offering_id,session_date,week_no', (session_id, oid, dt, week))
                            for s in enrolled:
                                habit = .56 if s['index'] == 10 else s['habit']
                                if s['index'] == 11:
                                    habit = 1.0
                                if s['index'] in (12, 13) and week > 5:
                                    habit = .35
                                status = 'PRESENT' if rng.random() < habit else 'ABSENT'
                                if status == 'PRESENT' and rng.random() < .07:
                                    status = 'LATE'
                                elif status == 'ABSENT' and rng.random() < .04:
                                    status = 'EXCUSED'
                                w.add('attendance', 'session_id,student_id,status', (session_id, s['id'], status))
                                if current and sid == 1 and section == 'A' and week == 8 and day == 4:
                                    attendance_import.append((s['roll'], str(dt), status))
                    specs = [('QUIZ', i+1, week, 2.5) for i, week in enumerate((2, 4, 6, 9, 11, 13))]
                    specs += [('ASSIGNMENT', i+1, week, 3.75) for i, week in enumerate((3, 6, 10, 14))]
                    specs += [('MIDTERM', 1, 8, 20), ('END_SEM', 1, 16, 50)]
                    totals = defaultdict(float)
                    for kind, number, week, weight in specs:
                        if current and week > 8:
                            continue
                        assessment_id += 1
                        title = f'{kind.replace("_", " ").title()} {number}'
                        due = start + timedelta(weeks=week-1, days=5)
                        w.add('assessments', 'id,offering_id,type,title,max_marks,weight,due_date,week_no',
                              (assessment_id, oid, kind, title, 100, weight, due, week))
                        for s in enrolled:
                            pre = [grade_history.get((s['id'], p), 7) for p in PREREQS.get(sid, [])]
                            foundation = (sum(pre) / len(pre) - 7) * 1.1 if pre else 0
                            base = 91 if s['index'] == 10 else (34 if s['index'] == 11 else s['ability'])
                            if s['index'] in (12, 13) and week > 5:
                                base -= 34
                            score = round(max(0, min(100, base + foundation + difficulties[sid] + rng.gauss(0, s['consistency']))), 2)
                            missing = kind == 'ASSIGNMENT' and (rng.random() < (.15 if base < 50 else .025) or s['index'] == 14)
                            late = not missing and kind == 'ASSIGNMENT' and rng.random() < .18
                            delay = rng.randint(1, 4) if late else 0
                            submitted = None if missing else datetime.combine(due + timedelta(days=delay), datetime.min.time())
                            if missing:
                                score = 0
                            w.add('assessment_scores', 'assessment_id,student_id,marks_obtained,submitted_at,status',
                                  (assessment_id, s['id'], score, submitted, 'MISSING' if missing else ('LATE' if late else 'SUBMITTED')))
                            totals[s['id']] += score * weight / 100
                            if current and sid == 1 and section == 'A' and kind == 'QUIZ' and number == 3:
                                scores_import.append((title, s['roll'], score, str(submitted or '')))
                    if not current:
                        for s in enrolled:
                            final = round(totals[s['id']], 2)
                            _, grade, gp = next(g for g in GRADES if final >= g[0])
                            grade_history[s['id'], sid] = gp
                            w.add('final_results', 'student_id,offering_id,final_score,grade,grade_points', (s['id'], oid, final, grade, gp))
                    elif sid in (1, 11):
                        for s in enrolled:
                            label = {10: 'HIGH_SCORE_LOW_ATTENDANCE', 11: 'PERFECT_ATTENDANCE_LOW_SCORES',
                                     12: 'DECLINE_AFTER_WEEK_5', 13: 'DECLINE_AFTER_WEEK_5', 14: 'MISSING_ASSIGNMENTS',
                                     58: 'LATERAL_ENTRY', 59: 'LATERAL_ENTRY'}.get(s['index'])
                            if label:
                                edges.append((s['roll'], oid, label))
    w.close()
    with (out / 'seed_generated.sql').open('a', encoding='utf-8') as f:
        f.write('SET FOREIGN_KEY_CHECKS=1;\nUPDATE settings SET current_week_override=8 WHERE id=1;\n')
    for filename, headers, rows in [
        ('import_attendance.csv', ('roll_no', 'date', 'status'), attendance_import),
        ('import_scores.csv', ('assessment_title', 'roll_no', 'marks', 'submitted_at'), scores_import),
        ('edge_cases.csv', ('roll_no', 'offering_id', 'scenario'), edges)]:
        with (out / filename).open('w', newline='', encoding='utf-8') as f:
            csv.writer(f).writerows([headers] + rows)
    print('Generated fake data:', dict(w.counts))
    print('Output directory:', out)
    return dict(w.counts)


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--batches', type=int, default=6)
    parser.add_argument('--out', type=Path)
    args = parser.parse_args()
    generate(args.batches, args.out)
