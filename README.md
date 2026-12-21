# Student Performance Predictor

A working academic analytics project with student, faculty and administrator workspaces. The interface is named **Semester**. It uses Java 21 / Spring Boot 3 / JdbcTemplate, handwritten MySQL 8 SQL, Python 3.11 / FastAPI / scikit-learn, and plain HTML, CSS and JavaScript. Chart.js 4.4.8 is vendored locally with its MIT license. No runtime CDN, Docker, frontend framework, cloud API or tracking service is used.

Supporting packages are needed: httpx for FastAPI/HTTP tests, PyMySQL for evaluation and SQL loading, and python-dotenv for shared local configuration.

## Setup on Windows 11

Install Java 21, Maven 3.9+, Python 3.11 and MySQL 8. Add Java, Maven and Python to PATH. Use a dedicated local development MySQL instance. The default app database port is 3307; both web services bind to loopback.

```powershell
Copy-Item .env.example .env
python -m venv .venv
.\.venv\Scripts\python -m pip install -r ml-service/requirements.txt
```

Edit `.env`: set DB credentials, a random JWT secret of at least 32 bytes, a random ML internal key, and DEMO_PASSWORD. For example, this generates a secret without printing it:

```powershell
$newSecret=[Convert]::ToBase64String([System.Security.Cryptography.RandomNumberGenerator]::GetBytes(48))
# Paste the value into JWT_SECRET in your local .env; do not commit that file.
```

If you use a portable MySQL installation, this optional helper initializes an isolated `.mysql/data` directory and starts port 3307. Its initial root account has no password and is for loopback development only; use your normal configured MySQL instance otherwise.

```powershell
.\scripts\start_mysql.ps1 -MySqlBin 'D:\programs\mysql\mysql-8.4.3-winx64\bin'
```

Generate and load the fake data. `setup_db.py` refuses to overwrite existing `spp` tables. If your MySQL root has a password, set `DB_ROOT_PASSWORD` and optionally `DB_ROOT_USER` in the current PowerShell process before the load. They are needed only for schema/account setup and the separate benchmark.

```powershell
.\.venv\Scripts\python samples/generate.py
# For an existing MySQL root password: $env:DB_ROOT_PASSWORD = 'your-local-root-password'
.\.venv\Scripts\python scripts/setup_db.py
```

The loader creates `spp` and `spp_dw`, loads defaults and sample records, installs triggers and ETL/views, grants an app account access to both schemas, grants the evaluation account SELECT-only access, and performs initial ETL. Python uses TLS for MySQL authentication; the development connection accepts the local server certificate. Configure certificate verification before adapting this to a remote database.

## Run

```powershell
.\run.ps1
```

Open `http://127.0.0.1:8080` by default. This workspace's `.env` uses **8088** for the app and **8008** for ML because the default ports were occupied. `run.ps1` checks the configured ports before launching and writes logs under `.tools/`. It starts hidden processes; it does not start MySQL. `-SkipBuild` uses an existing jar; `-BackendOnly` starts just Java when ML is already running.

Bootstrap the real checkpoint features, train all six models, and populate current predictions:

```powershell
.\.venv\Scripts\python -u scripts/bootstrap_demo.py
```

The equivalent UI flow is administrator → Warehouse & ETL → Run ETL → Prediction models → Train all checkpoints. Training selects models on validation data and tests on the latest completed term. Larger data may take several minutes. Health endpoints are backend `/health` and ML `/health` with the `X-Internal-Key` header. To run ML manually, first load ML_INTERNAL_KEY from `.env` into the process, then run:

```powershell
Set-Location ml-service
..\.venv\Scripts\python -m uvicorn app:app --host 127.0.0.1 --port 8001 --no-access-log
```

Use the configured ML_SERVICE_URL port (8008 in this workspace) instead of 8001 when applicable.

## Demo accounts

All demo passwords come from **DEMO_PASSWORD in `.env`**, hashed with BCrypt cost 12 by the generator. The example development value is `AcademicDemo42!`; change it before generating data if you prefer a different value. Generated demo accounts are ready to explore; newly created accounts must change their temporary password first.

| Role | Email |
|---|---|
| Administrator | admin@spp.local |
| Faculty | faculty1@spp.local (faculty1 through faculty8 exist) |
| Student | 2026cs016@spp.local |
| Lateral-entry student | 2025cs059@spp.local |

Sample names are entirely fake. The six-batch dataset contains 360 students, 15 curriculum subjects, 11 terms, 160 offerings and a current odd term at week 8. `samples/edge_cases.csv` identifies the lateral-entry, low-attendance high-score, perfect-attendance low-score, declining-performance and missing-assignment examples. A larger dataset is generated with `--batches 20 --out samples/benchmark`.

## Verify and evaluate

```powershell
mvn -f backend/pom.xml test
.\.venv\Scripts\python -m pytest ml-service/tests -q
.\.venv\Scripts\python scripts/verify_database.py
.\.venv\Scripts\python scripts/smoke_test.py
.\.venv\Scripts\python scripts/verify_checkpoints.py
.\.venv\Scripts\python evaluation/benchmark.py --batches 20
.\.venv\Scripts\python evaluation/evaluate.py
```

Run the smoke test after bootstrapping. It imports both sample CSVs, checks ownership and token lifecycle, explores a student scenario and graph, acknowledges a support alert, verifies account lockout, and finalizes a dedicated synthetic test offering. It leaves its isolated test accounts inactive and its test term planned. The database verifier temporarily edits one open-offering mark and restores it. The benchmark uses separate schemas and requires root credentials for its initial load. Evaluation itself uses only DB_EVAL_USER and refuses broad/write grants.

Evaluation writes `evaluation/results/results.md`, machine-readable metrics, early-warning / ablation / confusion-matrix PNGs, and the measured query benchmark. Generated reports and figures are included in Git; local databases, trained models, dependencies and generated seed/import files remain excluded. Full phase-by-phase source paths, run instructions, verified outcomes and practical limits are recorded in [docs/phase-report.md](docs/phase-report.md).

## Academic rules

Final score: quizzes 15%, assignments 15%, midterm 20%, end-semester 50%; each assessment stores its own share. The stored grade scale is O ≥90, A+ ≥80, A ≥70, B+ ≥60, B ≥55, C ≥50, P ≥40, F <40. Support labeling defaults to final score <50 and attendance requires 75%; both are database settings. PRESENT and LATE count, EXCUSED is excluded. There are 16 weeks and model checkpoints at 0, 4, 6, 8, 10 and 12.

Week 0 uses prerequisite history and prior CGPA only. Later checkpoint features use assessment/session weeks up to that checkpoint and hide marks submitted later. CGPA, prerequisite grades and subject difficulty use strictly earlier terms. Model train/validation/test splits are chronological; validation alone chooses models, recall threshold and score-band radius. Explainable factors compare with the validation reference cohort. A what-if changes a local feature copy and never writes marks or attendance.

When changing the at-risk outcome threshold, run ETL **and retrain models**; attendance threshold/week changes need ETL to refresh support signals. Historical alert records remain available for review. Predictions are saved per model/checkpoint; refreshing the same version/checkpoint replaces its latest within-checkpoint estimate.

## Structure and syllabus mapping

| Subject area | Code / evidence |
|---|---|
| ADBMS | `database/`: 3NF, checks, keys, triggers, stored procedure, star schema, rollup/window analytics, benchmark |
| Core Java | `backend/.../model`, `graph`, `features`, `service`: records, collections, algorithms, CSV, HTTP client |
| Software Engineering | MVC layers, validated request records, transaction boundaries, JUnit/pytest and smoke tests; class/use-case diagrams |
| Graph Theory | Kahn topological order, DFS cycle path and reachability, BFS depths, weighted prerequisite mastery, dynamic-programming longest chain |
| Machine Learning | `ml-service/training.py`: imputation, regression/classification selection, recall calibration, residual bands and permutation explanations |
| Data Analytics | `evaluation/`: held-out metrics, baselines, ablation, lead time, group checks and figures |
| Web / Security | `frontend/` plus Java `security/`: responsive vanilla UI, local charts/SVG, BCrypt, JWT, ownership and revocation |

See [API reference](docs/api.md), [architecture](docs/architecture.md), [ER and star schema](database/design.md), [class diagram](docs/class-diagram.md), and [use cases](docs/use-case.md).

## Screenshots

Verified desktop and mobile screenshots are saved in `docs/screenshots/` after the browser inspection. The overview, student detail and prerequisite graph are also available live in the local app. Screenshot data is synthetic.

![Faculty overview](docs/screenshots/desktop-viewport.jpg)

## Responsible use and scope

Predictions are advisory, displayed with contributing factors and uncertainty. No penalties are applied automatically. Faculty should discuss circumstances with students and use the dashboard to offer support. Synthetic accuracy is not real-world validation, and the section/lateral-entry group check is limited. This is a local academic project: it does not include production deployment, email delivery, account recovery, or external integrations. Do not expose the development servers or development database publicly.
