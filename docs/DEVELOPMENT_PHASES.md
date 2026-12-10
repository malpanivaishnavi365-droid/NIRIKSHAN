# DEVELOPMENT PHASES: NIRIKSHAN (निरीक्षण)
### Implementation Roadmap & Milestone Strategy

---

## Roadmap Overview

```
+---------------------------------------------------------------------------------------------------------+
|                                        PHASED ROADMAP EXECUTION                                         |
+-------------------+-------------------+-------------------+-------------------+-------------------------+
| PHASE 0           | PHASE 1           | PHASE 2           | PHASE 3           | PHASE 4 & 5             |
| Architecture &    | Core Platform &   | AI Engines Core   | Triangulation &   | Frontend Dashboard &    |
| Synthetic Data    | PostGIS Schema    | Development       | Composite Scorer  | System Hardening        |
| 1-2 Weeks         | 2-3 Weeks         | 3-4 Weeks         | 2-3 Weeks         | 3-4 Weeks               |
+-------------------+-------------------+-------------------+-------------------+-------------------------+
```

---

## Phase 0: Foundations, Architecture & Synthetic Data Framework
*Target Duration: Weeks 1 – 2*

### Objectives
Establish the monorepo structure, agree on inter-service REST contracts, generate reproducible synthetic fixtures with common evidence provenance, and create database seeder scripts without writing production application logic.

### Tasks & Deliverables
1. **Monorepo Directory Setup [PF]**:
   - Establish directories: `/backend`, `/frontend`, `/ai-service`, `/synthetic-data`, `/docker`, and `/docs`.
   - Setup Docker Compose definition running PostgreSQL 16+ with PostGIS.
2. **Reproducible Synthetic Data Generator & Fixtures [PF]**:
   - Python generator generating synthetic Indian parliamentary constituencies, districts, line departments (PWD, RES), contractors, and projects.
   - Model eSAKSHI data as **imported source records** with explicit provenance (`source_system = 'eSAKSHI_IMPORT'`).
   - Generate complete relational entities: `source_import_batches`, `imported_source_records`, `constituencies`, `members_of_parliament`, `district_authorities`, `implementing_agencies`, `contractor_records`, `work_orders`, `contractor_performance_observations`, `evidence_records`, `measurement_books`, `mb_entries`, `mb_rough_notebooks`, `rough_notes`, `milestone_bills`, `bill_items`, `bill_mb_item_mappings`, `payment_vouchers`, `project_photos`, `field_inspection_reports`, `risk_assessment_inspection_mappings`.
   - Export generated data into deterministic, reproducible **JSON and CSV fixtures** stored in `/synthetic-data/fixtures/`.
   - Implement database seeding scripts (`seed_database.py`) that ingest these fixtures directly into PostgreSQL/PostGIS.
   - Inject controlled synthetic anomalies for testing pipeline robustness:
     - 5% peer-group Schedule of Rates (SoR) unit cost outliers,
     - 5% spatial/semantic duplicates within configurable buffer rings (50m, 100m, 250m),
     - 10% timeline overruns based on administrative delays and contractor workload,
     - 7% progress-spend divergences,
     - 8% photo anomalies (Track A metadata consistency and Track B construction-stage classification mismatches).
3. **Data Integrity & Evaluation Safeguards [VF / AV]**:
   - Document that synthetic benchmarks serve only to test data flow and scoring mechanics, explicitly disclaiming real-world predictive accuracy. All confidence values in fixtures are marked as heuristic/illustrative.

### Exit Criteria
- Complete set of reproducible JSON/CSV fixtures in `/synthetic-data/fixtures/`.
- Working seeder script that boots up PostGIS in Docker and loads 1,000+ synthetic projects with all associated MB, billing, and photo evidence records.

---

## Phase 1: Core Platform & PostGIS Domain Schema
*Target Duration: Weeks 3 – 5*

### Objectives
Build the Java 21 / Spring Boot 3.x core backend with PostgreSQL/PostGIS, managing the eSAKSHI state lifecycle, role-based access control, evidence record ingestion, independent field inspection logging ($1:N$ on projects), and 1:N risk assessment persistence with junction mapping.

### Tasks & Deliverables
1. **Relational & Spatial Database Implementation [VF / PF]**:
   - Implement complete entity schema defined in `ARCHITECTURE_NOTES.md`.
   - Common Evidence Provenance fields on all evidence tables (`source_type`, `source_reference_id`, `record_date`, `ingestion_timestamp`, `document_reference_uri`, `verification_status`).
   - Support independent `field_inspection_reports` directly linked to projects ($1:N$) with optional $M:N$ `risk_assessment_inspection_mappings`.
   - PostGIS spatial indexing (`GIST` on `location_geom`).
2. **Three-Tier Security & Workflow Engine [VF / PF]**:
   - Spring Security RBAC managing NIRIKSHAN application roles (`NIRIKSHAN_ADMIN`, `RISK_ANALYST`, `DISTRICT_REVIEWER`, `FIELD_INSPECTOR`) while recording field actors (`JE`, `EE`, `Contractor`) as evidence references.
   - State transition engine tracking imported eSAKSHI milestones.
3. **Evidence Ingestion & Document Manager [PF]**:
   - Ingestion APIs for Measurement Book folios, rough MB Notebook entries, running bills, and photos.
   - Secure ephemeral evidence stream token generator (5-minute TTL) for computer vision processing.
   - Asynchronous scheduled batch runners (`@Scheduled`) in Spring Boot to trigger analytical sweeps across active projects.

### Exit Criteria
- Spring Boot service fully operational with automated Flyway/Liquibase PostGIS migrations.
- Unit and integration tests achieving $> 80\%$ code coverage on workflow transitions and RBAC checks.

---

## Phase 2: AI Analytics Microservice & Individual Engines
*Target Duration: Weeks 6 – 9*

### Objectives
Develop and validate the five analytical engines in Python FastAPI as a stateless analytical service, adhering strictly to non-accusatory verification priority semantics and strictly typed reference arrays.

### Tasks & Deliverables
1. **Engine 1: Granular Cost Anomaly Detection [PF]**:
   - Evaluates claimed rates against Spring-supplied peer group distribution statistics (sample count, mean, stddev, median, IQR, SoR reference).
   - Returns `supportingEvidenceRefs` for MB entries.
2. **Engine 2: NLP + GIS Deduplication [PF]**:
   - Multi-lingual Sentence-BERT (`paraphrase-multilingual-MiniLM-L12-v2`) text embedding pipeline.
   - Executes semantic similarity and distance calculations *only* against Spring-supplied duplicate candidate projects.
   - Returns candidate project IDs strictly under `supportingProjectRefs`.
3. **Engine 3: Delay Prediction Engine [PF]**:
   - LightGBM regressor trained on project features (administrative delay, contractor concurrent load, monsoon season factor, agency velocity).
   - Returns contractor record IDs strictly under `supportingRecordRefs`.
4. **Engine 4: Progress-Expenditure Consistency Engine [PF]**:
   - Calculation of Progress-Spend Divergence Index ($\Delta_{PSD}$) and temporal check between MB entry dates and bill vouchers.
   - Returns `supportingEvidenceRefs`.
5. **Engine 5: Decoupled Visual Evidence Analysis [PF]**:
   - **Track A (Metadata Consistency Checks)**: Evaluates EXIF coordinates and capture timestamps as consistency indicators (not proof of authenticity), alongside Perceptual Hashing (`imagehash.phash`) deduplication.
   - **Track B (Construction-Stage Classification)**: Ingests image stream via ephemeral token into memory; CNN classifies construction phase (`Pre-commencement` to `Completed`) and compares against claimed milestone.

### Exit Criteria
- All 5 engines running in FastAPI service accessible via synchronous REST endpoint `/api/v1/ai/assess-project`.
- Stateless execution with zero direct database connectivity from the AI service.

---

## Phase 3: Cross-Evidence Triangulation & Decoupled Composite Scoring
*Target Duration: Weeks 10 – 12*

### Objectives
Wire synchronous REST calls between Spring Boot and FastAPI, implement cross-evidence triangulation, and output the pure anomaly-based 0–100 Verification-Priority Score alongside the Data Completeness Index, supporting nullable score handling when no engines are evaluated.

### Tasks & Deliverables
1. **Synchronous Inter-Service Orchestration [PF]**:
   - Spring Boot REST client invoking FastAPI endpoint `/api/v1/ai/assess-project` synchronously with sanitized evidence inputs, candidate projects, and peer stats.
   - Spring Boot `@Scheduled` batch runner scanning active projects nightly or per milestone update.
2. **Cross-Evidence Triangulation Rules [PF]**:
   - Triangulate MB physical measurements against billed line items via `bill_mb_item_mappings`.
   - Triangulate photo visual stage against claimed milestone percentage.
   - Triangulate photo EXIF GPS against PostGIS project coordinates.
   - Cross-check contractor past delay history with reported concurrent workload.
3. **Decoupled Scoring Architecture [PF]**:
   - Normalized weighted anomaly verification priority formula bounded in $[0.0, 100.0]$.
   - When no engines are evaluated ($E = \emptyset$), returns `verificationPriorityScore: null`, `priorityLevel: 'NOT_EVALUATED'`, and `completenessStatus: 'INSUFFICIENT_EVIDENCE_FIELD_VERIFICATION_RECOMMENDED'`.
   - Structured factor attribution linking every analytical driver to strictly typed references (`supportingEvidenceRefs`, `supportingProjectRefs`, `supportingRecordRefs`).
   - Persist historical assessment records in `project_risk_assessments`.

### Exit Criteria
- End-to-end evaluation latency $< 1.5\text{ seconds}$ per project.
- Score response payload containing full factor breakdown and actionable audit questions.

---

## Phase 4: Frontend Intelligence Dashboard & Field Verification Portal
*Target Duration: Weeks 13 – 15*

### Objectives
Build the React 18+ frontend using Tailwind CSS, TypeScript, and Leaflet + React-Leaflet for interactive spatial risk visualization, adhering strictly to display guidance for unassessed projects.

### Tasks & Deliverables
1. **Executive Command Dashboard [PF]**:
   - Priority queue of projects ranked by Verification-Priority Score (0–100). Projects with null scores display "Not evaluated" in neutral grey (never "0" or "Low Risk").
   - Independent Data Completeness status badges highlighting missing evidence.
   - Faceted filters by Constituency, Implementing Agency, Contractor, and Anomaly Type.
2. **Interactive Geospatial Map (Leaflet) [PF]**:
   - Visualizing project coordinates with color-coded risk markers (Green, Yellow, Orange, Red, Grey for unassessed).
   - Configurable proximity buffer overlays (50m, 100m, 250m) visualizing spatial duplicate clusters.
3. **Project Evidence Dossier [PF]**:
   - Multi-tab layout: Overview, Financial & Running Bills, Measurement Book folios, Photo Timeline, Contractor Performance, Independent Field Inspections, and 1:N Risk Assessment History.
   - Decoupled photo viewer showing Track A metadata consistency and Track B visual stage classification.
4. **Field Verification & Audit Feedback [PF]**:
   - Downloadable Inspection Brief for field engineers with supporting evidence citations.
   - Form to log field inspection reports independently of risk assessments.

### Exit Criteria
- Responsive, accessible React web application fully integrated with Spring Boot APIs.
- Successful demonstration of full user flow from priority flag to field verification resolution.

---

## Phase 5: System Hardening, Evaluation & Deployment Readiness
*Target Duration: Weeks 16 – 18*

### Objectives
Finalize containerization, conduct security audits, and prepare pilot demonstration packaging.

### Tasks & Deliverables
1. **Security & Data Isolation Audit [VF / PF]**:
   - OWASP top 10 compliance audit; strict district-level data tenant isolation.
   - Immutable audit logging of all state transitions and score modifications.
2. **Deployment Packaging [PF]**:
   - Production Docker Compose profiles and Kubernetes deployment manifests.
   - Comprehensive operations guide and API documentation (Swagger/OpenAPI).

### Exit Criteria
- System passes automated security scans with zero high/critical vulnerabilities.
- Single-command containerized deployment running smoothly.
