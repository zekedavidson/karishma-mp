# API reference

All `/api` endpoints except login require `Authorization: Bearer <token>`. Tokens expire after 30 minutes. The backend checks the database account, active flag, token version and route role on every request. Responses use snake_case for database-derived records and the documented request record names for writes. Dates are ISO 8601. Validation errors return `{code,message,details?}`; CSV details include physical line numbers. A finalized offering returns 409 on attempted edits.

| Role | Method | Path | Body / query |
|---|---|---|---|
| Public | POST | /api/auth/login | email, password |
| Signed in | POST | /api/auth/logout | none |
| Signed in | POST | /api/auth/change-password | currentPassword, newPassword |
| Admin | GET / POST / PUT | /api/admin/users | Create: email, name, role, temporaryPassword; student profile: rollNo, batchYear, section, lateralEntry. Update: id, email, name, role, active |
| Admin | GET / POST | /api/admin/subjects | code, name, credits, semesterNo |
| Admin | POST / DELETE | /api/admin/subjects/{id}/prerequisites/{prereqId} | none |
| Admin | GET / POST | /api/admin/terms | name, startDate, status |
| Admin | GET / POST | /api/admin/offerings | subjectId, termId, section, facultyId |
| Admin | POST | /api/admin/offerings/{id}/enrollments | studentIds: [ids] |
| Admin | POST | /api/admin/etl/run | none |
| Admin | GET | /api/admin/etl/runs | none |
| Admin | POST | /api/admin/models/train | none; can take several minutes |
| Admin | GET | /api/admin/models | none |
| Admin | GET | /api/admin/analytics | termId (0 = all) |
| Admin | GET | /api/admin/audit | from, to, actorId (0 = all); latest 500 |
| Admin | GET / PUT | /api/admin/settings | atRiskBelow, attendanceRequired, currentWeekOverride (null = calendar) |
| Faculty / admin | GET | /api/faculty/offerings | none |
| Faculty / admin | GET | /api/faculty/offerings/{id}/students | none |
| Faculty / admin | GET | /api/faculty/offerings/{id}/trends | none |
| Faculty / admin | GET | /api/faculty/offerings/{id}/entry | Entry helper: sessions, assessments, roster, attendance and scores |
| Faculty / admin | POST | /api/faculty/offerings/{id}/sessions | date, weekNo |
| Faculty / admin | PUT | /api/faculty/sessions/{id}/attendance | [{studentId,status}] |
| Faculty / admin | POST | /api/faculty/offerings/{id}/assessments | type, title, maxMarks, weight, dueDate, weekNo |
| Faculty / admin | PUT | /api/faculty/assessments/{id}/scores | [{studentId,marks,submittedAt,status}] |
| Faculty / admin | POST | /api/faculty/offerings/{id}/import | multipart file, kind=attendance or scores |
| Faculty / admin | POST | /api/faculty/offerings/{id}/finalize | none; UI asks for confirmation |
| Faculty / admin | GET | /api/faculty/alerts | none |
| Faculty / admin | PUT | /api/faculty/alerts/{id} | status: ACKNOWLEDGED or RESOLVED, note |
| Student | GET | /api/student/overview | none; user id always comes from authenticated actor |
| Student | GET | /api/student/subjects/{offeringId} | none; self-enrollment required |
| Student | POST | /api/student/subjects/{offeringId}/what-if | attendance_pct, upcoming_quiz_pct, upcoming_assignment_pct (0..100) |
| Student | GET | /api/student/graph | none |
| Student | GET | /api/student/alerts | none |
| Signed in | GET | /api/subjects/graph | none |

Admin may use faculty routes for any offering; student routes remain student-only. Roles or arbitrary student ids supplied in payloads cannot change the authenticated actor. The SPA uses a single shared HTML entry with role-specific navigation; direct hash routes still face server API authorization.

Internal ML endpoints require `X-Internal-Key`, including `/health`. `/train` accepts `rows:[{checkpoint_week,term_id,section,features,final_score}]` and `at_risk_below`. An optional ISO `term_start` on each row preserves calendar order when term ids differ from date order; Java and evaluation supply it. Legacy direct callers without dates must supply chronological numeric term ids. `/predict` accepts `checkpoint_week` and `items:[{key,features}]`; each returned item includes the model version, score, band, probability, level and available top factors. `/models` lists complete saved model versions. Neither names nor emails are included in those requests.
