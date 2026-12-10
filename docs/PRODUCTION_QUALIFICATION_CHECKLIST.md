# NIRIKSHAN (निरीक्षण) — Production Qualification Checklist
## Phase 5 Infrastructure Handover & Go-Live Verification

### Checklist Matrix

| Qualification Area | Requirement | Verification Method | Status |
|---|---|---|---|
| **Database Engine** | PostgreSQL 16 provisioned with PostGIS 3.4 spatial extension | `SELECT PostGIS_Version();` | ⏳ Phase 5 Manual Dependency |
| **Database Migrations** | Flyway V1 (Initial Schema) and V2 (Performance Indexes) applied | `mvnw flyway:info` | ⏳ Phase 5 Manual Dependency |
| **Database Integration Tests** | `NirikshanSchemaValidationTest`, `DatabaseSeederIntegrationTest`, `ProjectSeederRollbackTest` passing | `mvnw test -Dtest=...` | ⏳ Phase 5 Manual Dependency |
| **OIDC / Keycloak Provider** | Production JWKS URI configured with RSA256 signature verification | Set `NIRIKSHAN_JWT_JWK_SET_URI` | ⏳ Phase 5 Manual Dependency |
| **Object Storage** | Private S3/MinIO bucket provisioned with IAM least-privilege | Deploy `StorageService` S3 adapter | ⏳ Phase 5 Manual Dependency |
| **Antivirus Daemon** | ClamAV or commercial scanning daemon active on evidence upload pipe | Deploy `AntivirusScanner` integration | ⏳ Phase 5 Manual Dependency |
| **AI Microservice Runtime** | FastAPI service running with 4+ Uvicorn workers | Verify `/api/v1/ai/assess-project` | ⏳ Phase 5 Manual Dependency |
| **Distributed Load Testing** | k6 load test executed to 1,000 VUs against staging cluster | Run `load-testing/k6-load-test.js` | ⏳ Phase 5 Manual Dependency |
| **Disaster Recovery Drill** | Simulated backup snapshot and isolated dry-run restore drill | Run recovery runbook | ⏳ Phase 5 Manual Dependency |
| **Software Baseline** | All Java non-DB unit tests passing (252+ tests) | `mvnw test` | ✅ **PASSED (RC-1)** |
| **AI Unit Tests** | All Python tests passing (138 tests) | `pytest` | ✅ **PASSED (RC-1)** |
| **Frontend Production Build** | TypeScript build passing with code splitting (1,607 modules) | `npm.cmd run build` | ✅ **PASSED (RC-1)** |
| **Security Response Headers** | OWASP nosniff, DENY, CSP, no-cache headers active | `SecurityHeadersFilter` verified | ✅ **PASSED (RC-1)** |
