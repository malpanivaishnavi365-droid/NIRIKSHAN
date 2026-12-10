# AGENTIC AI — VERIFIED TEST RESULTS

## 1. AI Service (`ai-service/`)
- **Command:** `cd ai-service; python -m unittest discover -s tests -v`
- **Result:** **Ran 147 tests in 0.073s — OK** (`138` existing engine/orchestrator tests + `9` new `test_agentic_layer.py` tests).

## 2. Backend (`backend/`)
- **Command:** `cd backend; .\mvnw.cmd test -Dtest="!NirikshanSchemaValidationTest,!DatabaseSeederIntegrationTest,!ProjectSeederRollbackTest"`
- **Result:** **Tests run: 298, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS** (`44.705 s`). Includes `AgenticGovernanceTest` (`4` tests), `AuthControllerTest` (`2` tests), `PublicCitizenControllersTest` (`5` tests), `JanAavashyaktaServiceTest` (`5` tests), `CitizenObservationServiceTest` (`2` tests), `PublicProjectServiceTest` (`1` test), plus all `279` baseline tests.
- **Excluded:** 3 DB-dependent integration test classes (`NirikshanSchemaValidationTest`, `DatabaseSeederIntegrationTest`, `ProjectSeederRollbackTest`) require a live PostgreSQL 16 + PostGIS instance.

## 3. Frontend (`frontend/`)
- **Command:** `cd frontend; npm.cmd run build` (`tsc && vite build`)
- **Result:** **EXIT 0 — built in 7.40s** (`1,620` modules transformed, 0 TypeScript errors).
