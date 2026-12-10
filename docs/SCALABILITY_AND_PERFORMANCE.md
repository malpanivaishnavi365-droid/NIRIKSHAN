# NIRIKSHAN (निरीक्षण) — Scalability, Concurrency & Performance Architecture
## Design Target: 1,000 Concurrent Users

### 1. Concurrency Capacity Objectives

| Stage | Concurrent Users (VUs) | Target RPS | DB Pool Size (Hikari) | App Replicas | Focus Area |
|---|---|---|---|---|---|
| **Initial** | 50–100 | 50–150 req/s | 10–20 connections | 1 | Local / Single Node Evaluation |
| **Growth 1** | 250 | 250–500 req/s | 30–50 connections | 2 | Primary/Replica DB Separation |
| **Growth 2** | 500 | 500–1,000 req/s | 60–100 connections | 3–4 | Distributed Gateway & Caching |
| **Target** | 1,000 | 1,000–2,500 req/s | 100–150 connections | 4–6 | Clustered Microservices + Redis |
| **Future Peak** | 5,000–10,000 | 5,000–15,000 req/s | Sharded Postgres / Aurora | 10+ | Edge CDN + Asynchronous AI Queue |

*Note: 1,000 concurrent users is a documented engineering capacity objective. True validation requires Phase 5 execution in a production-like infrastructure cluster.*

---

### 2. Backend Architecture Improvements

#### 2.1 Stateless REST Operations
- Spring Boot session management is strictly `SessionCreationPolicy.STATELESS`.
- Every request is authenticated via signed JWT bearer tokens (`JwtAuthenticationConverter`), enabling transparent horizontal scaling across multiple container instances behind a round-robin load balancer.

#### 2.2 Database Connection Pool Optimization (HikariCP)
- Default configuration in `application.yml` is set to `maximum-pool-size: 10`, `minimum-idle: 2` for lightweight offline developer setups.
- For 1,000 concurrent users:
  ```yaml
  spring:
    datasource:
      hikari:
        maximum-pool-size: 50          # Per application node (x4 nodes = 200 pool)
        minimum-idle: 10
        idle-timeout: 30000
        connection-timeout: 20000
        max-lifetime: 1800000
  ```

#### 2.3 Elimination of Open-Session-in-View (OSIV)
- `spring.jpa.open-in-view: false` is enforced in `application.yml`.
- All database transactions terminate strictly within the service layer (`@Transactional(readOnly = true)`), preventing database connection leaks during long-running HTTP serialization.

---

### 3. Database Indexing Strategy (Flyway Migration V2)

To ensure sub-50ms query latency under 1,000 concurrent requests, migration `V2__performance_and_scalability_indexes.sql` introduces non-destructive covering indexes:

1. **`idx_projects_state_district_status`**: Accelerates district reviewer and state analyst filtered queries (`state, district, status`).
2. **`idx_risk_assessments_proj_timestamp_id`**: Accelerates deterministic assessment history and latest assessment lookup (`project_id, assessment_timestamp DESC, id DESC`).
3. **`idx_milestone_bills_project_status` & `idx_bill_items_bill_id`**: Accelerates deep dossier aggregation without full table scans.
4. **`idx_mb_entries_mb_id_item_seq`**: Accelerates measurement book folio reconciliation queries.
5. **`idx_field_inspections_project_date` & `idx_project_photos_project_captured`**: Speeds up chronological timeline rendering.

---

### 4. AI Service Scalability & Bottleneck Mitigation

#### 4.1 Stateless FastAPI Worker Model
- The AI service exposes `/api/v1/ai/assess-project` as a synchronous CPU-bound evaluation service.
- Uvicorn workers handle incoming JSON payloads with isolated memory spaces.
- Geospatial queries utilize fast Haversine calculations before dispatching to heavy PostGIS functions.
- Perceptual image hashing (pHash) comparisons are cached in memory during batch submissions to prevent $O(N^2)$ cross-comparisons.

#### 4.2 Timeout & Circuit Breaking
- Backend client (`AiServiceClient.java`) enforces a strict timeout (`nirikshan.ai-service.timeout-ms: 5000`).
- If the AI engine experiences transient spikes under heavy load, requests fail fast with clean error diagnostics rather than exhausting backend worker threads.

---

### 5. Frontend Performance & Code Splitting

Vite production build utilizes dynamic `React.lazy()` chunking to minimize initial bundle size and initial load time:
- Core UI shell (Navbar, Role Switcher, Dashboards): **286.42 kB** (84.98 kB gzip).
- GIS Map Page (Leaflet / PostGIS GeoJSON): **161.32 kB** (47.44 kB gzip) — loaded only when the user clicks the Map tab.
- Project Detail Dossier (7-tab deep view): **41.48 kB** (9.29 kB gzip) — loaded only on dossier navigation.
- Project List Registry: **10.80 kB** (3.30 kB gzip).
- Analytics Charts: **7.70 kB** (2.35 kB gzip).

---

### 6. k6 Load Testing Execution Runbook

A production-ready k6 load testing suite is supplied in `load-testing/k6-load-test.js`.

#### 6.1 Prerequisites
- Install k6: `choco install k6` or download binary from [k6.io](https://k6.io).
- Start backend: `.\mvnw.cmd spring-boot:run`
- Start AI service: `uv run uvicorn app.main:app --port 8000`

#### 6.2 Running the 1,000 VU Target Test
```bash
# Run against local demonstration environment
k6 run --env NIRIKSHAN_API_URL=http://localhost:8080/api/v1 load-testing/k6-load-test.js
```

#### 6.3 Monitored SLIs / SLOs
- **$p(95)$ Latency:** $< 500\text{ms}$
- **$p(99)$ Latency:** $< 1,200\text{ms}$
- **Error Rate:** $< 1.0\%$ across all virtual users
- **Dossier Fetch Latency:** $< 400\text{ms}$
