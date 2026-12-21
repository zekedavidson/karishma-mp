# Database design

The operational schema is in third normal form: accounts, role profiles, subjects, terms and offerings each own their attributes. Enrollments and prerequisite edges resolve many-to-many relationships. Attendance depends on (session, student), scores on (assessment, student), and final results on (student, offering). Grade thresholds and academic settings are stored once. Offering uniqueness is (subject, term, section). All tables use InnoDB; foreign keys, unique keys and checks are declared in `schema.sql`.

```mermaid
erDiagram
    users ||--o| students : profile
    users ||--o| faculty : profile
    faculty ||--o{ course_offerings : teaches
    terms ||--o{ course_offerings : contains
    subjects ||--o{ course_offerings : offered_as
    subjects ||--o{ subject_prerequisites : foundation
    subjects ||--o{ subject_prerequisites : dependent
    students ||--o{ enrollments : joins
    course_offerings ||--o{ enrollments : includes
    course_offerings ||--o{ class_sessions : holds
    class_sessions ||--o{ attendance : records
    students ||--o{ attendance : attends
    course_offerings ||--o{ assessments : sets
    assessments ||--o{ assessment_scores : receives
    students ||--o{ assessment_scores : earns
    course_offerings ||--o{ final_results : concludes
    students ||--o{ final_results : receives
    students ||--o{ alerts : receives
    users ||--o{ audit_log : acts
```

`ActorTransactions` binds a transaction to one JdbcTemplate connection. Its first statement sets `@app_user_id`; a `finally` block clears the variable before the connection returns to the pool. Database triggers audit inserts, updates and deletes of attendance, scores and final results, with JSON before/after values and numeric record keys. Before triggers reject attendance and score changes in finalized offerings, even if the application is bypassed. Seed data is loaded before installing triggers so the audit log describes actual demo edits. Trigger definitions are committed in full; `scripts/generate_triggers.py` reproduces them.

```mermaid
erDiagram
    dim_student ||--o{ fact_weekly_engagement : student
    dim_offering ||--o{ fact_weekly_engagement : offering
    dim_student ||--o{ fact_assessment_score : student
    dim_offering ||--o{ fact_assessment_score : offering
    dim_student ||--o{ fact_final_result : student
    dim_offering ||--o{ fact_final_result : offering
    dim_student ||--o{ fact_feature_snapshot : student
    dim_offering ||--o{ fact_feature_snapshot : offering
    dim_student ||--o{ fact_prediction : student
    dim_offering ||--o{ fact_prediction : offering
    dim_subject ||--o{ dim_offering : subject
    dim_term ||--o{ dim_offering : term
    dim_offering ||--o{ agg_offering_week : summary
```

| Table | Grain |
|---|---|
| fact_weekly_engagement | Student × offering × week |
| fact_assessment_score | Student × assessment |
| fact_final_result | Student × offering |
| fact_feature_snapshot | Student × offering × checkpoint |
| fact_prediction | Student × offering × checkpoint × model version |
| agg_offering_week | Offering × week |

Dimensions have surrogate keys and unique operational ids. The student dimension deliberately contains no names or emails. `available_week` in assessment facts preserves the boundary between an assessment's due week and the week a late submission became available. A week-4 snapshot treats a week-5 submission as missing instead of revealing its future mark.

`etl_refresh()` acquires a MySQL advisory lock, captures the next watermark, records its run and starts a transaction. Dimensions are upserted. New enrollments and `etl_changes` after the previous successful watermark identify affected student–offering pairs. Source triggers write change records for inserts, edits and deletes, including session and assessment changes; this also handles deletion tombstones. Facts are upserted for affected pairs, vanished assessment/final facts are removed, and only affected offering summaries are refreshed. Successful runs commit and advance the watermark. Exceptions roll back facts, mark the run failed and release the lock. Repeated no-change upserts preserve row values and report zero affected fact rows.

Feature backfill and predictions run after the fact transaction. They are separate from `etl_runs` status: a model-service outage can occur after facts loaded successfully, and the API reports that error. Snapshots are regenerated in one transaction with a per-context history cache. Prediction history is retained across checkpoints and model versions. Alerts have unique deterministic deduplication keys.

The warehouse's trend query uses the primary key of `agg_offering_week` and unique offering id lookup. The equivalent operational query uses `(offering_id, week_no)` on sessions and the attendance primary key, then aggregates session rows and assessment scores. Run the actual benchmark with:

```powershell
.\.venv\Scripts\python evaluation/benchmark.py --batches 20
```

This creates independent `spp_benchmark` and `spp_dw_benchmark` schemas, refuses to replace a different existing benchmark size, loads 1,200 synthetic students and 811,440 attendance records, and saves `EXPLAIN FORMAT=JSON` plans plus 15-repeat median timings to `evaluation/results/query-benchmark.json`. On the verification machine the measured medians were 3.000 ms operational versus 0.556 ms warehouse. These are local warm-cache measurements, not a general performance guarantee. The benchmark preserves the application schemas.
