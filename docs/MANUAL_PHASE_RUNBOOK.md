# NIRIKSHAN — Manual Phase Runbook (Phases 5A–5F)
**Target Phase:** Manual Infrastructure, Integration & Staging Qualification  
**Status:** Software Release Candidate 1 (RC-1) Approved for Handover  
**Prerequisites:** Root/Administrator access to host environment or Kubernetes cluster.

---

## 1. Overview of Manual Work Boundaries

The following phases are explicitly reserved for manual execution with real infrastructure and services:

```
+---------------------------------------------------------------------------------+
|                        MANUAL QUALIFICATION PHASES                              |
+-----------+-----------------------------------+---------------------------------+
| Phase 5A  | PostgreSQL 16 & PostGIS 3.4 Setup | Provision RDBMS & run Flyway    |
| Phase 5B  | Database Integration Test Suite   | Execute 3 database test classes |
| Phase 5C  | Synthetic Data Seeder Execution   | Populate 5 project fixtures     |
| Phase 5D  | Microservice Federation Test      | Verify Java <-> Python <-> DB   |
| Phase 5E  | Real OIDC Identity Provider Setup | Configure Keycloak / Auth0 IdP  |
| Phase 5F  | Staging Qualification & Smoke Ops | 15 Endpoints end-to-end check   |
+-----------+-----------------------------------+---------------------------------+
```

---

## Phase 5A: PostgreSQL 16 & PostGIS 3.4 Setup and Flyway Migration

### Step 1: Provision PostgreSQL with PostGIS
Using Docker / Container runtime:
```bash
docker run -d \
  --name nirikshan-postgres \
  -e POSTGRES_DB=nirikshan_db \
  -e POSTGRES_USER=nirikshan_admin \
  -e POSTGRES_PASSWORD=nirikshan_secret \
  -p 5432:5432 \
  postgis/postgis:16-3.4
```

### Step 2: Initialize PostGIS Extension & Test Database
Create the dedicated test database required by `DatabaseTestIsolationGuard`:
```bash
docker exec -it nirikshan-postgres psql -U nirikshan_admin -d nirikshan_db -c "CREATE EXTENSION IF NOT EXISTS postgis;"
docker exec -it nirikshan-postgres psql -U nirikshan_admin -d postgres -c "CREATE DATABASE nirikshan_test_db OWNER nirikshan_admin;"
docker exec -it nirikshan-postgres psql -U nirikshan_admin -d nirikshan_test_db -c "CREATE EXTENSION IF NOT EXISTS postgis;"
```

### Step 3: Execute Baseline Flyway Migration
Navigate to `backend/` and run Flyway migration against the application database:
```bash
./mvnw flyway:migrate \
  -Dflyway.url=jdbc:postgresql://localhost:5432/nirikshan_db \
  -Dflyway.user=nirikshan_admin \
  -Dflyway.password=nirikshan_secret
```

### Step 4: Verify Table Count (Exact 30 Tables)
```sql
SELECT count(*) FROM information_schema.tables 
WHERE table_schema = 'public' AND table_type = 'BASE TABLE';
```
*Expected Result:* Exactly **31 tables** (the 30 application tables defined in `V1__initial_schema.sql` plus `flyway_schema_history`).

---

## Phase 5B: Full Database Integration Test Execution

Once PostgreSQL/PostGIS is running, execute the three database integration test classes (4 test methods) that were safely excluded during non-database runs:

```bash
cd backend
./mvnw.cmd test "-Dtest=NirikshanSchemaValidationTest,DatabaseSeederIntegrationTest,ProjectSeederRollbackTest"
```

### Verified Test Classes & Methods:
1. `NirikshanSchemaValidationTest.java` (1 method): `contextLoads()` — validates Hibernate entity mappings against PostGIS schema.
2. `DatabaseSeederIntegrationTest.java` (2 methods): `testSeedDatabaseSuccess()`, `testSeederIsIdempotent()` — verifies seeder transaction execution.
3. `ProjectSeederRollbackTest.java` (1 method): `testRollbackOnFailure()` — verifies transactional rollback on injection of corrupted data.

*Note on Fictitious Test Classes:* `PostGisGeometryMappingTest` does not exist in the repository and should not be invoked.

---

## Phase 5C: Synthetic Data Seeder Execution

Populate the database with the five deterministic MPLADS project fixtures:

```bash
cd synthetic-data
python -m venv venv
.\venv\Scripts\Activate.ps1
pip install -r requirements.txt

# Run the deterministic generator and seeder:
python generator/main.py --output fixtures/
python -m seeder.main --db-url postgresql://nirikshan_admin:nirikshan_secret@localhost:5432/nirikshan_db
```

### Verification Query:
```sql
SELECT 
  (SELECT count(*) FROM projects) as total_projects,
  (SELECT count(*) FROM contractor_records) as total_contractors,
  (SELECT count(*) FROM work_orders) as total_work_orders,
  (SELECT count(*) FROM project_photos) as total_photos;
```

---

## Phase 5D: Live Microservice Federation Test

### Step 1: Start Python AI Microservice
```bash
cd ai-service
uv run uvicorn app.main:app --host 0.0.0.0 --port 8000
```
Verify health:
```bash
curl http://localhost:8000/api/v1/health
# Expected: {"status":"UP","service":"nirikshan-ai-service","version":"0.1.0","phase":"Phase 1 Scaffolding"}
```

### Step 2: Start Spring Boot Backend
```bash
cd backend
.\mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=dev
```
Verify health:
```bash
curl http://localhost:8080/api/v1/actuator/health
```

### Step 3: Trigger Live End-to-End Assessment
```bash
curl -X POST http://localhost:8080/api/v1/projects/<PROJECT_UUID>/assessments \
  -H "Authorization: Bearer mock-jwt-admin-nationwide" \
  -H "Content-Type: application/json"
```
Verify synchronous assessment evaluation across all 5 engines, database persistence in `project_risk_assessments`, and immutable audit trail in `audit_events`.

---

## Phase 5E: Real OpenID Connect (OIDC) Identity Provider Setup

To transition from `local-demo` mock tokens to enterprise OIDC authentication:

### Step 1: Keycloak / IdP Configuration
1. Realm Name: `nirikshan`.
2. Client ID: `nirikshan-api`.
3. Protocol Mappers (Client Scopes):
   - `roles`: Token Claim Name `roles`, Multivalued: `true`. Must issue canonical roles: `NIRIKSHAN_ADMIN`, `RISK_ANALYST`, `DISTRICT_REVIEWER`.
   - `district`: User Attribute `district`, Token Claim Name `district`.
   - `state`: User Attribute `state`, Token Claim Name `state`.
   - `nationwide_access`: User Attribute `nationwide_access`, Token Claim Name `nationwide_access` (boolean).

### Step 2: Configure Production Environment
Set in `.env` / Kubernetes deployment manifest:
```env
SPRING_PROFILES_ACTIVE=prod
NIRIKSHAN_JWT_ISSUER_URI=https://auth.nirikshan.gov.in/realms/nirikshan
NIRIKSHAN_JWT_JWK_SET_URI=https://auth.nirikshan.gov.in/realms/nirikshan/protocol/openid-connect/certs
NIRIKSHAN_JWT_AUDIENCE=nirikshan-api
```

---

## Phase 5F: Staging Qualification & Smoke Verification

Execute smoke tests across all 15 domain endpoints:
1. `GET /api/v1/projects` (listProjects)
2. `GET /api/v1/projects/{id}` (getProjectMaster)
3. `GET /api/v1/projects/{id}/dossier` (getProjectDossier)
4. `GET /api/v1/projects/{id}/financials` (getProjectFinancials)
5. `GET /api/v1/projects/{id}/measurement-books` (getProjectMeasurementBooks)
6. `GET /api/v1/projects/{id}/bills` (getProjectBills)
7. `GET /api/v1/projects/{id}/work-orders` (getProjectWorkOrders)
8. `GET /api/v1/projects/{id}/inspections` (getProjectInspections)
9. `GET /api/v1/projects/{id}/evidence` (getProjectEvidence)
10. `POST /api/v1/projects/{id}/assessments` (assessProject)
11. `GET /api/v1/projects/{id}/assessments` (getAssessmentHistory)
12. `GET /api/v1/projects/{id}/assessments/latest` (getLatestAssessment)
13. `GET /api/v1/contractors/{id}` (getContractor)
14. `GET /api/v1/analytics/summary` (getSummary)
15. `GET /api/v1/analytics/districts` (getDistricts)

Verify that:
- Every endpoint returns HTTP 200 for authorized callers.
- HTTP 403 Forbidden is strictly returned when accessing resources outside caller's district or state jurisdiction.
- Correlation IDs (`X-Correlation-ID`) are echoed in response headers.
- Zero mock identities are accepted under the production profile.
