# Phase implementation and verification

Complete file contents are written in this repository. All commands are PowerShell, from the project root. The final integrated checks supplement component checks performed during implementation. This machine uses `D:\programs\apache-maven-3.9.9\bin\mvn.cmd`; commands below assume Maven on PATH.

## Phase 0 — scaffold and synthetic data

Files: `.env.example`, `.gitignore`, `backend/pom.xml`, `backend/src/main/java/edu/spp/Application.java`, `backend/src/main/resources/application.properties`, `ml-service/{requirements.txt,app.py}`, `samples/generate.py`, `docs/architecture.md`.

Run: `python -m venv .venv`; `.\.venv\Scripts\python -m pip install -r ml-service/requirements.txt`; `.\.venv\Scripts\python samples/generate.py`; `.\run.ps1`.

Verified: Java 21 and Python 3.11 available; scaffold compiled; generator wrote all four requested files. The baseline contains 360 fake students, 8 faculty, 1 admin, 15 subjects, 16 prerequisite edges, 11 terms, 160 offerings, 213,360 attendance rows, 53,340 scores and 4,150 completed results. Both HTTP health endpoints returned `status: ok` during integration; ML health requires its internal key. The final seed targets approximately 15% at-risk outcomes including explicit low-score/declining edge cases. Dependencies were downloaded using network-enabled execution. The local app uses 8088 and ML 8008 because the default ports belonged to existing services.

## Phase 1 — operational database

Files: `database/{schema.sql,triggers.sql,seed.sql,design.md}`, `scripts/{generate_triggers.py,db.py,setup_db.py,start_mysql.ps1,verify_database.py}`.

Run: `.\.venv\Scripts\python scripts/setup_db.py`; `.\.venv\Scripts\python scripts/verify_database.py`.

Verified: full schema and generated inserts load on isolated MySQL 8.4.3 in `.mysql/data`. A direct mark edit produces a JSON audit row with the correct actor. MySQL itself rejects changes in finalized offerings. The loader refuses to overwrite existing operational tables. A development reseed was restricted to schemas created in this session and guarded by checking the server's project-local data directory; existing external databases were not touched.

## Phase 2 — warehouse and ETL

Files: `database/{dw_schema.sql,etl.sql,views.sql,analytics.sql}`, `backend/.../etl/EtlService.java`, `evaluation/benchmark.py`; expanded `database/design.md`.

Run: `.\.venv\Scripts\python scripts/verify_database.py`; `.\.venv\Scripts\python evaluation/benchmark.py --batches 20`.

Verified: incremental procedure loads dimensions, facts and summaries. A no-change rerun preserves counts and SHA-256 content checksums and reports zero changed fact rows. Editing one score updates one assessment fact (MySQL reports 2 affected rows for an upsert update); the verifier restores it. Pending source changes are loaded before comparing repeated runs. Tombstones support deletions. Assessment `available_week` hides future late submissions. Risk summary versions are retained per checkpoint.

The separate 20-batch benchmark contains 1,200 students and 811,440 attendance records. Across 15 warm-cache repetitions, actual median faculty-query times were **3.000 ms operational / 0.556 ms warehouse**. EXPLAIN selects `ix_sessions_offering_week`, attendance/score primary keys, the unique offering index and the summary primary key. Complete plans and timings: `evaluation/results/query-benchmark.json`. The benchmark preserves application schemas.

## Phase 3 — MVC core and data entry

Files: Java `model/{Actor,Requests}`, `repository/DbRepository`, `service/{ApiException,ActorTransactions,AcademicRules,Csv,EntryService,AdminService,DashboardService}`, `controller/{ErrorAdvice,AdminController,FacultyController,StudentController}`, core JUnit tests, `docs/{class-diagram,use-case}.md`.

Run: `mvn -f backend/pom.xml test`; `.\.venv\Scripts\python scripts/smoke_test.py`.

Verified: 39.99/F, 40/P and 90/O grade boundaries; weighted final score; LATE/EXCUSED attendance rules; quoted CSV fields; both sample CSV imports; invalid CSV line numbers and all-or-nothing behavior. A dedicated synthetic test offering finalizes missing marks to zero and produces 40/P; further edits return 409. Offering-row locks serialize finalization against data entry. SQL is confined to the repository and SQL files. HTTP test accounts are deactivated after the tests, and test terms remain planned.

## Phase 4 — security

Files: Java `security/{TokenService,AuthFilter,AccessPolicy}`, `service/AuthService`, `controller/AuthController`, `SecurityTest`, `LockoutTest`; ML internal-key dependency.

Run the JUnit, pytest and smoke commands in the final checklist below.

Verified: role × route-group matrix; student self access; faculty ownership; faculty/admin route refusals; forced password change; logout, password-change and role-change revocation; inactive accounts; five-attempt lockout; audited actor; finalized-offering conflicts. Export escapes formula-leading cells. API responses use no-store, and the filter supplies CSP, nosniff and no-referrer headers. All ML endpoints require the internal key and launch on loopback.

The first HTTP lockout test caught a JDBC DATETIME mapping mismatch. Lock timing and its boolean flag now use MySQL UTC, with atomic failed-attempt increments; the corrected HTTP test passes. Passing tests may print transitive-library deprecation and Mockito/JVM-agent warnings.

## Phase 5 — prerequisite graph

Files: Java `graph/{SubjectGraph,GraphService}`, `SubjectGraphTest`; shared and student graph routes.

Run: `mvn -f backend/pom.xml test`.

Verified on a six-node graph: cycle rejection with path, semester order, BFS depths, weighted prerequisite math, missing grades, nearest tie-breaking root cause, descendant counts and longest chain. The live API returns all 15 curriculum subjects and layout. SVG nodes support keyboard activation and have a relationship-table fallback.

## Phase 6 — features and ML

Files: Java `features/FeatureService`, `client/MlClient`, `FeatureLeakageTest`, `LateSubmissionTest`; `ml-service/{training.py,tests/test_models.py}`.

Run: `mvn -f backend/pom.xml test`; `.\.venv\Scripts\python -m pytest ml-service/tests -q`; `.\.venv\Scripts\python -u scripts/bootstrap_demo.py`.

Verified: 27,260 checkpoint snapshots built; all six models trained and saved. Validation selects models, thresholds and residual bands; explanations use validation importance, medians/IQR and correlation direction. The newest completed term is held out. Optional `term_start` metadata, supplied by Java and evaluation, preserves calendar order even when term ids were created out of order; legacy direct ML calls without dates use numeric term order.

Leakage tests pass: week-5 rows do not affect week-4 features; current-term outcomes do not enter history; a week-5 late submission remains missing in week 4; midterms are null before week 8; week 0 excludes engagement and subject difficulty. Pytest covers missing-midterm imputation, save/load, recall calibration (including a zero threshold), service authorization, and chronological splitting.

Synthetic test MAE of selected models at weeks 0/4/6/8/10/12 is approximately **2.948 / 2.699 / 2.571 / 2.236 / 2.195 / 2.195** score points. These results are not real-world validation.

## Phase 7 — predictions and alerts

Files: Java `service/PredictionService`, dashboard/persistence integration, `scripts/verify_checkpoints.py`.

Run: `.\.venv\Scripts\python -u scripts/bootstrap_demo.py`; `.\.venv\Scripts\python scripts/smoke_test.py`; `.\.venv\Scripts\python scripts/verify_checkpoints.py`.

Verified: every one of the **590 current enrollments** has a week-8 prediction; 2,360 current-term checkpoint predictions are generated per model. Lateral entry produces PREREQ_GAP, high-score/low-attendance examples produce ATTENDANCE_SHORTAGE, and decliners produce RISK_UP. Alert keys do not duplicate. What-if uses copied features and returns a bounded score and delta without writing marks or attendance. Recovery uses the configured attendance target and remaining sessions. Temporarily switching the demo to weeks 4 and 0 does not expose later stored predictions; the verifier restores week 8.

## Phase 8 — frontend

Files: `frontend/{index.html,styles.css,app.js,favicon.svg}`, `frontend/vendor/{chart.umd.js,Chart.js-LICENSE.md}`, `PRODUCT.md`, `.impeccable/config.json`, screenshot evidence and final design documentation.

Run: `.\run.ps1`, open the configured backend URL, and use the README demo accounts.

Verified in the actual browser: faculty login, real overview/trends/roster; student cards, Algorithms detail, reasons, attendance calculator and working what-if result; prerequisite selection; administrator analytics and user view. No console errors were observed. Widths 1440, 390 and the user's 638px were inspected; the mobile document has no horizontal overflow. Wide tables scroll in their own keyboard-focusable regions. The UI includes sorting, loading, empty/error states, formula-safe CSV export, sessionStorage JWT and role-specific navigation; the API independently refuses forbidden access.

The detector ran once in degraded regex mode because optional parser packages were unavailable, with no mechanical findings; that is not a computed-contrast audit. An independent review requested a bounded fix batch: truthful foundation count, inert closed mobile navigation, search focus, chart legends/contrast, complete scatter fallback data and metadata below subject headings. Those fixes are followed by screenshot verdict verification. See `docs/visual-review.md` for the final disposition.

## Phase 9 — evaluation

Files: `evaluation/{evaluate.py,benchmark.py}`, generated `evaluation/results/{results.md,metrics.json,early-warning.png,ablation.png,confusion-matrices.png,query-benchmark.json}`.

Run: `.\.venv\Scripts\python evaluation/evaluate.py`.

Verified: evaluation uses the SELECT-only account and writes regression/classification metrics, subject-specific earlier-term and projected-internal baselines, confusion matrices, early-warning curves, graph ablation, lead time, section/lateral-entry group errors, measured query timings and limitations. No measurements are inferred. Generated reports and figures are included in Git for review; local models and runtime data remain excluded.

## Phase 10 — finish

Files: `README.md`, `run.ps1`, `docs/{api,er,star-schema,phase-report}.md`, `scripts/{bootstrap_demo,smoke_test,verify_checkpoints}.py`, screenshots/provenance, design and review records.

Final verification commands:

```powershell
mvn -f backend/pom.xml package
.\.venv\Scripts\python -m pytest ml-service/tests -q
.\.venv\Scripts\python scripts/verify_database.py
.\.venv\Scripts\python scripts/smoke_test.py
.\.venv\Scripts\python scripts/verify_checkpoints.py
node --check frontend/app.js
```

The final suites contain **18 passing JUnit tests** and **6 passing pytest tests**. Database integration, the complete HTTP smoke flow, and checkpoint-override verification pass. The jar is `backend/target/spp-1.0.0.jar`. The app remains running at `http://127.0.0.1:8088`, with ML on 8008 and isolated MySQL on 3307.

Practical limits: all data is synthetic; no real-world or comprehensive fairness validation; no email/account-recovery workflow; local development credentials/TLS configuration must be replaced before remote deployment. Feature backfill/prediction follows atomic fact ETL and can fail separately. Historical alerts remain available after settings changes. An at-risk outcome threshold change requires retraining. No requested runtime component was substituted.
