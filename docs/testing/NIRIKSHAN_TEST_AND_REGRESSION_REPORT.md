# NIRIKSHAN — TEST AND REGRESSION REPORT

**Document ID:** `NIR-TST-001`  
**Execution Date:** 2026-12-09  
**Baseline Commit:** `6c48a65f63cdd79c867aed7f7ec702b4dfe22a18` (with post-audit safe fixes applied)

---

## 1. AI Service Unit Tests (`ai-service/`)

- **Command:** `cd ai-service; python -m unittest discover -s tests -v`
- **Result:** **PASSED** (`Ran 138 tests in 0.023s — OK`)
- **Passed:** 138 | **Failed:** 0 | **Skipped:** 0
- **Suites:** `test_cost_anomaly_engine.py` (16), `test_delay_prediction_engine.py` (19), `test_duplicate_detection_engine.py` (35), `test_progress_expenditure_engine.py` (25), `test_scoring_orchestrator.py` (6), `test_synthetic_contract.py` (8), `test_visual_evidence_engine.py` (29).

---

## 2. Backend Unit & Slice Tests (`backend/`)

- **Command:** `cd backend; .\mvnw.cmd test -Dtest="!NirikshanSchemaValidationTest,!DatabaseSeederIntegrationTest,!ProjectSeederRollbackTest"`
- **Result:** **BUILD SUCCESS** (`20.355 s`)
- **Passed:** 292 | **Failed:** 0 | **Errors:** 0 | **Skipped:** 0 (3 DB-dependent integration test classes excluded due to no live PostgreSQL/PostGIS instance in the environment).
- **Note:** `NirikshanSchemaValidationTest`, `DatabaseSeederIntegrationTest`, and `ProjectSeederRollbackTest` require a live `nirikshan_test_db` PostgreSQL + PostGIS instance and could not be executed in this environment.

---

## 3. Frontend Build & Tests (`frontend/`)

- **Command:** `cd frontend; npm.cmd run build` (`tsc && vite build`)
- **Result:** **EXIT 0 — BUILT IN 4.34s** (1,610 modules transformed, 0 TypeScript errors).
- **Automated Unit / E2E Tests:** **0** (`frontend/package.json` has no test runner or `*.test.*` / `*.spec.*` files).
