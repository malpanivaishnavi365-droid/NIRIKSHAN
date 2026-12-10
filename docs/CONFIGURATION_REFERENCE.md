# NIRIKSHAN — Configuration & Environment Reference
**Specification Version:** Release Candidate 1 (RC-1 Verified)  
**Target Environments:** Development (`dev`), Local Demo (`local-demo`), Testing (`test`), Staging (`staging`), Production (`prod`)

---

## 1. Spring Boot Backend Configuration

Configuration file: `backend/src/main/resources/application.yml`  
Runtime: Spring Boot 3.3.5 / Adoptium Java 21 LTS

| Variable Name | Default Value | Description | Production Guidance |
|---------------|---------------|-------------|---------------------|
| `SERVER_PORT` | `8080` | Port for the embedded Tomcat web server | Bind behind TLS reverse-proxy |
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://localhost:5432/nirikshan_db` | JDBC connection string to PostgreSQL RDBMS | Must point to PostgreSQL 16+ instance with PostGIS 3.4+ |
| `SPRING_DATASOURCE_USERNAME` | `nirikshan_admin` | Database username | Dedicated service account with restricted DDL rights |
| `SPRING_DATASOURCE_PASSWORD` | `nirikshan_secret` | Database user password | Strong secret via Kubernetes Secret / Vault |
| `NIRIKSHAN_JWT_ISSUER_URI` | *empty* | OIDC Provider Issuer URL (e.g., Keycloak, Auth0, Okta) | Must be verified HTTPS endpoint |
| `NIRIKSHAN_JWT_JWK_SET_URI` | *empty* | OIDC Provider JSON Web Key Set (JWKS) URL | Auto-discovered from issuer or set directly |
| `NIRIKSHAN_JWT_AUDIENCE` | `nirikshan-api` | Expected JWT `aud` claim | Configured in IdP client credentials |
| `NIRIKSHAN_JWT_ROLES_CLAIM_PATH`| `roles` | JWT claim path for roles array | Maps to `ROLE_NIRIKSHAN_ADMIN`, `ROLE_RISK_ANALYST`, `ROLE_DISTRICT_REVIEWER` |
| `NIRIKSHAN_JWT_DISTRICT_CLAIM_PATH` | `district` | JWT claim path for district jurisdiction string | Required for `ROLE_DISTRICT_REVIEWER` scoping |
| `NIRIKSHAN_JWT_STATE_CLAIM_PATH` | `state` | JWT claim path for state jurisdiction string | Required for `ROLE_RISK_ANALYST` scoping |
| `NIRIKSHAN_JWT_NATIONWIDE_CLAIM_PATH` | `nationwide_access` | Boolean JWT claim for nationwide data bypass | Authorized for nationwide `ROLE_NIRIKSHAN_ADMIN` / `ROLE_RISK_ANALYST` |
| `NIRIKSHAN_ADMIN_NATIONWIDE_ACCESS` | `false` | Fallback boolean flag to permit admin nationwide queries | Keep `false` in production unless explicitly authorized |
| `AI_SERVICE_BASE_URL` | `http://localhost:8000` | HTTP URL of the Python AI Microservice | Internal cluster DNS in production |
| `EVIDENCE_VAULT_PATH` | `/var/nirikshan/evidence` | Filesystem path storing photos and inspection documents | Mounted persistent volume (PV) |

---

## 2. Python AI Service Configuration

Configuration file: `ai-service/app/core/config.py`  
Runtime: Python 3.11+ / FastAPI

| Variable Name | Default Value | Description |
|---------------|---------------|-------------|
| `ENVIRONMENT` | `development` | Runtime environment name (`development`, `staging`, `production`) |
| `LOG_LEVEL` | `INFO` | Logging verbosity (`DEBUG`, `INFO`, `WARNING`, `ERROR`) |
| `MODELS_DIR` | `./models` | Directory path containing model artifacts |
| `WEIGHT_COST_ANOMALY` | `0.20` | Canonical weight for Engine 1 (Cost Outlier Detection) |
| `WEIGHT_DUPLICATE_DETECTION` | `0.25` | Canonical weight for Engine 2 (Duplicate & Split Billing) |
| `WEIGHT_DELAY_PREDICTION` | `0.15` | Canonical weight for Engine 3 (Milestone Delay Prediction) |
| `WEIGHT_PROGRESS_EXPENDITURE`| `0.20` | Canonical weight for Engine 4 (Expenditure-Progress Mismatch) |
| `WEIGHT_VISUAL_EVIDENCE` | `0.20` | Canonical weight for Engine 5 (Visual Evidence & Geotag Validation) |

---

## 3. Frontend Web Application Configuration

Configuration file: `frontend/vite.config.ts`  
Runtime: Node.js 20+ / React 18 / Vite / TypeScript

| Variable Name / Setting | Default Value | Description |
|-------------------------|---------------|-------------|
| `VITE_API_BASE_URL` | `/api/v1` | Base URL path for backend REST API calls |
| Vite Proxy Target | `http://localhost:8080` | Local dev server reverse proxy mapping `/api` to backend |

---

## 4. Local Demo Security Profile Boundary

To enable demonstration and UI evaluation without requiring a live Keycloak server:
- Profile: `local-demo`
- Spring Bean: `LocalDemoJwtDecoderConfig.java`
- Condition: Enabled **ONLY** when `nirikshan.security.mock-jwt-enabled=true` AND active profiles do NOT include `prod`, `production`, `staging`, or `live`.
- Guard: Fail-fast `@PostConstruct` check throws an `IllegalStateException` preventing Spring context startup if loaded in production environments.
- Accepted Demo Tokens:
  1. `mock-jwt-admin-nationwide` (`ROLE_NIRIKSHAN_ADMIN`, nationwide)
  2. `mock-jwt-analyst-up` (`ROLE_RISK_ANALYST`, state: Uttar Pradesh)
  3. `mock-jwt-reviewer-varanasi` (`ROLE_DISTRICT_REVIEWER`, state: Uttar Pradesh, district: Varanasi)
  4. `mock-jwt-reviewer-gorakhpur` (`ROLE_DISTRICT_REVIEWER`, state: Uttar Pradesh, district: Gorakhpur)
