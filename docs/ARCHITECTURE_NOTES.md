# ARCHITECTURE NOTES: NIRIKSHAN (निरीक्षण)
### Technical Architecture, Complete Entity Relationships, API Contracts & Assumptions

---

## 1. System Architecture & Orchestration Boundary

NIRIKSHAN adopts a service-oriented, modular monorepo architecture with a strict orchestration boundary:
- **Presentation Layer (`/frontend`)**: React 18+ SPA with TypeScript, Tailwind CSS, and **Leaflet + React-Leaflet** for spatial visualization.
- **Enterprise Core Backend (`/backend`)**: Java 21 / Spring Boot 3.x providing transactional management, eSAKSHI imported record harmonization, evidence ingestion, audit logging, and `@Scheduled` batch processing.
- **AI & Geospatial Intelligence Service (`/ai-service`)**: Python 3.11+ / FastAPI microservice implementing the five AI engines, Sentence-BERT semantic models, GeoPandas spatial operations, OpenCV perceptual hashing, CNN stage classification, and explainable score synthesis.
- **Spatial Relational Database**: PostgreSQL 16+ with **PostGIS** extension for spatial geometries (`GEOMETRY(Point, 4326)`), `GIST` indexes, and relational data integrity.

### 1.1 Strict Spring Boot $\leftrightarrow$ FastAPI Boundary & Data Delivery
1. **Single Source of Truth & Database Ownership**: The Java Spring Boot backend is the sole service connected to PostgreSQL/PostGIS and the document vault. The Python FastAPI service **has zero database connectivity** and operates statelessly.
2. **Spring Boot Candidate & Peer-Group Retrieval**:
   - **Cost Peer Groups**: Spring Boot queries its historical database to assemble sanitized peer-group distribution statistics (sample count, mean, stddev, median, IQR, rate period, region, and SoR reference code) for each work item being evaluated.
   - **NLP+GIS Candidates**: Spring Boot executes the initial PostGIS spatial query (`ST_DWithin`) and keyword pre-filter to retrieve a bounded list of nearby or potentially similar project candidates (with IDs, work codes, titles, descriptions, categories, coordinates, precision flags, and evidence references). FastAPI performs dense S-BERT semantic embeddings and exact geodetic distance verification *only* against these supplied candidates.
3. **Secure Ephemeral Image Delivery for Computer Vision**:
   - Classification cannot occur on pHash/EXIF alone. Spring Boot delivers images to FastAPI using **short-lived, access-controlled evidence tokens** (`GET /api/v1/evidence/stream/{token}`) with a 5-minute time-to-live (TTL), or via direct binary payload stream.
   - **Constraints**: Max file size 10 MB per image; supported MIME types `image/jpeg`, `image/png`; magic-byte validation; zero disk caching in FastAPI (in-memory buffer deleted immediately post-inference). No public URLs or local filesystem paths are ever exposed.
4. **Metadata Consistency vs. Authenticity**: EXIF and timestamp evaluations in Track A are explicitly classified as **metadata consistency checks** (testing coordinate proximity and timeline sequence plausibility), **not as definitive proof of photograph authenticity** (acknowledging that EXIF data can be altered or spoofed).
5. **Strictly Typed Finding References**: Analytical findings return strictly typed reference arrays:
   - `supportingEvidenceRefs`: Exclusively for evidence records (MB entries, photos, vouchers, bill folios).
   - `supportingProjectRefs`: Exclusively for project identifiers (duplicate candidate projects).
   - `supportingRecordRefs`: Exclusively for entity/administrative source records (contractors, work orders, sanctions).
6. **Heuristic Confidence Disclaimer**: All confidence values reported in API responses and synthetic examples are **heuristic estimates for system testing**, not statistically calibrated confidence intervals or claims of real-world predictive accuracy.

```mermaid
flowchart TB
    subgraph Client ["Frontend Layer (React 18 + TypeScript + Leaflet)"]
        UI_Dash["Executive Priority Queue Dashboard"]
        UI_Map["Geospatial GIS Map (Leaflet / PostGIS Points & Buffers)"]
        UI_Dossier["Project Evidence Dossier (MB, Bills, Photos)"]
        UI_Field["Field Verification & Audit Feedback Portal"]
    end

    subgraph Backend ["Core Enterprise Backend (Java 21 / Spring Boot 3.x - Orchestrator)"]
        API_GW["REST Controller & Spring Security (NIRIKSHAN RBAC)"]
        Import_Mgr["eSAKSHI Ingest & Provenance Harmonizer"]
        Evid_Ingest["Evidence Ingestion Manager (MB, Bills, Photos)"]
        Batch_Sched["@Scheduled Batch Assessment Runner"]
        Audit_Log["Immutable Audit Ledger & Activity Log"]
        Orchestrator["Analytics Request Orchestrator & Peer/Candidate Assembler"]
        Doc_Vault["Secure Ephemeral Evidence Token Issuer"]
    end

    subgraph Storage ["Spatial Persistence Layer (PostgreSQL 16 + PostGIS)"]
        DB_Imported[("Imported eSAKSHI Records<br/>Batches, Recommendations, Sanctions,<br/>Projects, Allocations")]
        DB_Field[("Field Engineering & Evidence Records<br/>MB Books, Rough Notes, RA/CC/Final Bills,<br/>Bill-MB Mappings, Vouchers, Contractors")]
        DB_Assessments[("Historical Risk Assessments (1:N)<br/>Priority Scores, Engine Results, Evidence Refs")]
        DB_Inspections[("Field Inspection Reports (1:N on Project)<br/>Ground Observations, Verification Status")]
        File_Store[("Controlled Evidence Document Vault<br/>Photos, Scans, Vouchers")]
    end

    subgraph AIService ["AI Analytics Microservice (Python 3.11+ / FastAPI - Stateless)"]
        F_API["FastAPI REST Endpoint (/api/v1/ai/assess-project)"]
        E1["Engine 1: Cost Anomaly (Evaluates against Spring-provided Peer Stats)"]
        E2["Engine 2: NLP + GIS Deduplication (S-BERT on Spring-supplied Candidates)"]
        E3["Engine 3: Delay Prediction (LightGBM Schedule Regressor)"]
        E4["Engine 4: Progress-Spend Consistency (Burn Rate vs. MB)"]
        subgraph E5_Decoupled ["Engine 5: Decoupled Visual Evidence"]
            E5A["Track A: Metadata Consistency Checks & pHash Deduplication"]
            E5B["Track B: CNN Construction Stage Classifier (Streams Ephemeral Bytes)"]
        end
        Scorer["Explainable Priority Scorer (Pure Anomaly Metric with Nullable Safety)"]
    end

    Client <-->|HTTPS / REST / JWT| API_GW
    API_GW --> Import_Mgr
    API_GW --> Evid_Ingest
    API_GW --> Audit_Log
    Import_Mgr --> DB_Imported
    Evid_Ingest --> DB_Field
    Evid_Ingest --> File_Store

    Orchestrator --> DB_Imported
    Orchestrator --> DB_Field
    Orchestrator --> DB_Assessments
    Orchestrator --> DB_Inspections
    Batch_Sched --> Orchestrator
    Doc_Vault --> File_Store

    Orchestrator <-->|Synchronous REST / JSON<br/>(Candidates, Peer Stats, Ephemeral Token)| F_API
    F_API -.->|Ephemeral Stream Read (5 min TTL)| Doc_Vault
    F_API --> E1 & E2 & E3 & E4 & E5A & E5B
    E1 & E2 & E3 & E4 & E5A & E5B --> Scorer
    Scorer --> F_API
    F_API -->|Attributed Engine Results & Scores| Orchestrator
    Orchestrator -->|Persist New Assessment| DB_Assessments
```

---

## 2. Complete Entity-Relationship Design (PostgreSQL + PostGIS Schema)

```
+-------------------------------------------------------------------------------------------------------------+
|                                     COMPLETE ENTITY RELATIONSHIP MODEL                                      |
+-------------------------------------------------------------------------------------------------------------+
| [SOURCE IMPORT & PROVENANCE LAYER]                                                                          |
|  SourceImportBatch (1) <────> (N) ImportedSourceRecord                                                      |
|  ImportedSourceRecord (1) <────> (1) Constituency / MP / DistrictAuthority / Project Master                |
|                                                                                                             |
| [OFFICIAL eSAKSHI WORKFLOW LAYER (Imported Records)]                                                        |
|  Constituency (1) <────> (N) Project Master                                                                 |
|  MemberOfParliament (1) <────> (N) Recommendation (1) <────> (1) Project Master                             |
|  DistrictAuthority (1) <────> (N) SanctionOrder (1) <────> (1) Project Master                               |
|  ImplementingAgency (1) <────> (N) WorkOrder (1) <────> (1) Project Master                                  |
|                                                                                                             |
| [CONTRACTOR TRACKING LAYER]                                                                                 |
|  ContractorRecord (1) <────> (N) WorkOrder                                                                  |
|  ContractorRecord (1) <────> (N) ContractorPerformanceObservation                                           |
|                                                                                                             |
| [FIELD ENGINEERING & MEASUREMENT LAYER]                                                                     |
|  Project Master (1) <────> (N) MeasurementBook (1) <────> (N) MBEntry                                       |
|  Project Master (1) <────> (N) MBRoughNotebook (1) <────> (N) RoughNote                                     |
|                                                                                                             |
| [BILLING & EXPENDITURE EVIDENCE LAYER]                                                                      |
|  Project Master (1) <────> (N) MilestoneBill (RA / CC / Final) (1) <────> (N) BillItem                      |
|  MilestoneBill (1) <────> (N) PaymentVoucher                                                                |
|  BillItem (M) <────> (N) MBEntry  [Via BillMBItemMapping junction table]                                    |
|                                                                                                             |
| [COMMON EVIDENCE & PHOTOGRAPHY LAYER]                                                                       |
|  Project Master (1) <────> (N) EvidenceRecord (1) <────> (0..1) ProjectPhoto                                |
|                                                                                                             |
| [INDEPENDENT FIELD INSPECTION LAYER]                                                                        |
|  Project Master (1) <────> (N) FieldInspectionReport [Independent 1:N on Projects; no AI required]          |
|                                                                                                             |
| [1:N RISK ASSESSMENT & M:N INSPECTION MAPPING LAYER]                                                        |
|  Project Master (1) <────> (N) ProjectRiskAssessment [1:N Historical Assessments]                           |
|  ProjectRiskAssessment (M) <────> (N) FieldInspectionReport [Via RiskAssessmentInspectionMapping junction]   |
|  ProjectRiskAssessment (1) <────> (N) EngineAssessmentResult (Engine 1..5 Results & States)                 |
|  EngineAssessmentResult (1) <────> (N) FindingEvidenceReference [Links findings strictly to EvidenceRecords]|
|  EngineAssessmentResult (1) <────> (N) FindingProjectReference [Links duplicate findings strictly to Proj] |
|  EngineAssessmentResult (1) <────> (N) FindingRecordReference [Application-validated Polymorphic Link]      |
|                                                                                                             |
| [AUDIT & GOVERNANCE LAYER]                                                                                  |
|  AuditEvent (Logs actor_id, role, action, target_entity, target_id, previous_state, new_state, timestamp)   |
+-------------------------------------------------------------------------------------------------------------+
```

### 2.1 Complete DDL Specifications (PostgreSQL 16 + PostGIS)

```sql
CREATE EXTENSION IF NOT EXISTS postgis;

-- =========================================================================
-- 1. IMPORT PROVENANCE & OFFICIAL eSAKSHI IMPORTED RECORDS
-- =========================================================================

CREATE TABLE source_import_batches (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    source_system VARCHAR(64) NOT NULL DEFAULT 'eSAKSHI_EXPORT',
    batch_reference VARCHAR(128) NOT NULL,
    import_type VARCHAR(32) NOT NULL, -- 'SCHEDULED_BATCH', 'MANUAL_IMPORT', 'CSV_FEED'
    imported_by VARCHAR(128) NOT NULL,
    started_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITH TIME ZONE,
    status VARCHAR(32) NOT NULL DEFAULT 'IN_PROGRESS',
    records_count INT DEFAULT 0,
    metadata JSONB
);

CREATE TABLE imported_source_records (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    import_batch_id UUID NOT NULL REFERENCES source_import_batches(id) ON DELETE CASCADE,
    source_entity_type VARCHAR(64) NOT NULL, -- 'PROJECT', 'RECOMMENDATION', 'SANCTION', 'ALLOCATION'
    source_record_id VARCHAR(128) NOT NULL,
    raw_payload JSONB NOT NULL,
    ingestion_timestamp TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_imported_records_batch ON imported_source_records (import_batch_id);

CREATE TABLE constituencies (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    source_record_ref UUID REFERENCES imported_source_records(id),
    name VARCHAR(128) NOT NULL,
    state VARCHAR(64) NOT NULL,
    house_type VARCHAR(32) NOT NULL, -- 'LOK_SABHA', 'RAJYA_SABHA'
    boundary_geom GEOMETRY(MultiPolygon, 4326),
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_constituencies_geom ON constituencies USING GIST (boundary_geom);

CREATE TABLE members_of_parliament (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    source_record_ref UUID REFERENCES imported_source_records(id),
    full_name VARCHAR(128) NOT NULL,
    house VARCHAR(32) NOT NULL,
    constituency_id UUID REFERENCES constituencies(id),
    tenure_start DATE NOT NULL,
    tenure_end DATE,
    nodal_district VARCHAR(64) NOT NULL
);

CREATE TABLE district_authorities (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    district_name VARCHAR(64) NOT NULL,
    state VARCHAR(64) NOT NULL,
    collector_designation VARCHAR(64) DEFAULT 'DISTRICT_MAGISTRATE',
    office_address TEXT
);

CREATE TABLE implementing_agencies (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    agency_name VARCHAR(128) NOT NULL,
    agency_type VARCHAR(64) NOT NULL, -- 'PWD', 'RES', 'CPWD', 'IRRIGATION', 'ULB'
    district VARCHAR(64) NOT NULL,
    state VARCHAR(64) NOT NULL
);

CREATE TABLE projects (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    source_record_ref UUID REFERENCES imported_source_records(id),
    work_code VARCHAR(64) UNIQUE NOT NULL, -- Central eSAKSHI Work Code
    title TEXT NOT NULL,
    description TEXT,
    work_category VARCHAR(64) NOT NULL, -- 'DRINKING_WATER', 'ROADS', 'EDUCATION', 'HEALTH'
    constituency_id UUID NOT NULL REFERENCES constituencies(id),
    mp_id UUID NOT NULL REFERENCES members_of_parliament(id),
    district_authority_id UUID REFERENCES district_authorities(id),
    implementing_agency_id UUID REFERENCES implementing_agencies(id),
    
    -- Geospatial Representation & Location Precision
    location_geom GEOMETRY(Point, 4326) NOT NULL,
    location_precision VARCHAR(32) DEFAULT 'APPROXIMATE_VILLAGE_CENTROID', -- 'EXACT_GPS', 'APPROXIMATE_VILLAGE_CENTROID', 'UNVERIFIED'
    village_town VARCHAR(128),
    block_tehsil VARCHAR(128),
    district VARCHAR(64) NOT NULL,
    state VARCHAR(64) NOT NULL,

    -- Financial Totals (INR)
    estimated_cost NUMERIC(14, 2) NOT NULL,
    sanctioned_amount NUMERIC(14, 2) NOT NULL,
    cumulative_expenditure NUMERIC(14, 2) DEFAULT 0.00,

    -- Lifecycle & Progress
    recommended_date DATE NOT NULL,
    sanction_date DATE,
    work_order_date DATE,
    stipulated_completion_date DATE,
    actual_completion_date DATE,
    reported_physical_progress_pct NUMERIC(5, 2) DEFAULT 0.00,
    status VARCHAR(32) NOT NULL DEFAULT 'RECOMMENDED',

    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_projects_geom ON projects USING GIST (location_geom);
CREATE INDEX idx_projects_work_code ON projects (work_code);
CREATE INDEX idx_projects_status ON projects (status);

CREATE TABLE recommendations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    source_record_ref UUID REFERENCES imported_source_records(id),
    project_id UUID NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    mp_id UUID NOT NULL REFERENCES members_of_parliament(id),
    recommendation_letter_ref VARCHAR(128),
    recommended_amount NUMERIC(14, 2) NOT NULL,
    recommendation_date DATE NOT NULL,
    priority_order INT DEFAULT 1
);

CREATE TABLE sanction_orders (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    source_record_ref UUID REFERENCES imported_source_records(id),
    project_id UUID NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    district_authority_id UUID NOT NULL REFERENCES district_authorities(id),
    as_number VARCHAR(128) NOT NULL,
    as_date DATE NOT NULL,
    fs_number VARCHAR(128) NOT NULL,
    fs_date DATE NOT NULL,
    sanctioned_amount NUMERIC(14, 2) NOT NULL,
    stipulated_months INT NOT NULL
);

-- =========================================================================
-- 2. CONTRACTOR TRACKING & OBSERVATIONS
-- =========================================================================

CREATE TABLE contractor_records (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    reported_name VARCHAR(128) NOT NULL,
    reporting_agency_id UUID REFERENCES implementing_agencies(id),
    registration_grade VARCHAR(32),
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE work_orders (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id UUID NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    contractor_id UUID NOT NULL REFERENCES contractor_records(id),
    work_order_number VARCHAR(128) NOT NULL,
    awarded_amount NUMERIC(14, 2) NOT NULL,
    issue_date DATE NOT NULL,
    stipulated_start_date DATE NOT NULL,
    stipulated_completion_date DATE NOT NULL,
    document_reference_uri TEXT
);

CREATE TABLE contractor_performance_observations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    contractor_id UUID NOT NULL REFERENCES contractor_records(id) ON DELETE CASCADE,
    project_id UUID REFERENCES projects(id),
    observation_type VARCHAR(64) NOT NULL, -- 'DELAY_NOTICE', 'DEFECT_NOTICE', 'COMPLETION_CERTIFICATE', 'WORKLOAD_SNAPSHOT'
    details TEXT NOT NULL,
    reported_delay_days NUMERIC(6, 2) DEFAULT 0.00,
    recorded_date DATE NOT NULL,
    reporting_officer_ref VARCHAR(128),
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

-- =========================================================================
-- 3. COMMON EVIDENCE PROVENANCE & REPOSITORY
-- =========================================================================

CREATE TABLE evidence_records (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id UUID NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    evidence_type VARCHAR(64) NOT NULL, -- 'PHOTO', 'MB_PAGE_SCAN', 'ROUGH_NOTE', 'BILL_DOCUMENT', 'VOUCHER'
    source_type VARCHAR(64) NOT NULL, -- 'STATE_PWD_E_MB', 'MOBILE_FIELD_CAPTURE', 'SCANNED_REGISTER', 'TREASURY_FEED'
    source_reference_id VARCHAR(128),
    record_date DATE,
    ingestion_timestamp TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    recorder_actor_ref VARCHAR(128),
    document_reference_uri TEXT NOT NULL,
    sha256_hash VARCHAR(64),
    file_mime_type VARCHAR(64),
    file_size_bytes BIGINT,
    verification_status VARCHAR(32) NOT NULL DEFAULT 'UNVERIFIED', -- 'UNVERIFIED', 'PENDING_INSPECTION', 'VERIFIED', 'DISPUTED'
    metadata JSONB
);
CREATE INDEX idx_evidence_records_proj ON evidence_records (project_id, evidence_type);

-- =========================================================================
-- 4. FIELD ENGINEERING & MEASUREMENT LAYER
-- =========================================================================

CREATE TABLE measurement_books (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id UUID NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    evidence_record_id UUID REFERENCES evidence_records(id),
    mb_number VARCHAR(64) NOT NULL,
    date_of_issue DATE,
    custodian_je_ref VARCHAR(128),
    supervising_ae_ref VARCHAR(128),
    status VARCHAR(32) DEFAULT 'IN_USE'
);

CREATE TABLE mb_entries (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    mb_id UUID NOT NULL REFERENCES measurement_books(id) ON DELETE CASCADE,
    folio_page_number VARCHAR(32) NOT NULL,
    entry_date DATE NOT NULL,
    
    item_code VARCHAR(64),
    normalized_item_description TEXT NOT NULL,
    specification_grade VARCHAR(64),
    sor_edition_year INT,
    region VARCHAR(64),
    
    number_of_units NUMERIC(10, 3) NOT NULL,
    length_m NUMERIC(10, 3),
    breadth_m NUMERIC(10, 3),
    depth_m NUMERIC(10, 3),
    total_quantity NUMERIC(12, 3) NOT NULL,
    unit_of_measure VARCHAR(16) NOT NULL,
    claimed_rate NUMERIC(12, 2) NOT NULL,
    total_amount NUMERIC(14, 2) NOT NULL,
    
    signed_by_je BOOLEAN DEFAULT TRUE,
    checked_by_ae BOOLEAN DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE mb_rough_notebooks (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id UUID NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    evidence_record_id UUID REFERENCES evidence_records(id),
    notebook_number VARCHAR(64) NOT NULL,
    issued_to_je VARCHAR(128) NOT NULL,
    issued_date DATE
);

CREATE TABLE rough_notes (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    notebook_id UUID NOT NULL REFERENCES mb_rough_notebooks(id) ON DELETE CASCADE,
    inspection_date DATE NOT NULL,
    raw_notes_text TEXT NOT NULL,
    page_reference VARCHAR(32),
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

-- =========================================================================
-- 5. BILLING & EXPENDITURE EVIDENCE LAYER
-- =========================================================================

CREATE TABLE milestone_bills (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id UUID NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    evidence_record_id UUID REFERENCES evidence_records(id),
    bill_number VARCHAR(64) NOT NULL,
    bill_type VARCHAR(32) NOT NULL, -- 'RUNNING_ACCOUNT', 'COMPLETION_CERTIFICATE', 'FINAL'
    claimed_amount NUMERIC(14, 2) NOT NULL,
    passed_amount NUMERIC(14, 2) NOT NULL,
    claimed_milestone_pct NUMERIC(5, 2) NOT NULL,
    submission_date DATE NOT NULL,
    approval_date DATE,
    status VARCHAR(32) NOT NULL DEFAULT 'SUBMITTED'
);

CREATE TABLE bill_items (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    bill_id UUID NOT NULL REFERENCES milestone_bills(id) ON DELETE CASCADE,
    item_sequence INT NOT NULL,
    description TEXT NOT NULL,
    claimed_quantity NUMERIC(12, 3) NOT NULL,
    rate NUMERIC(12, 2) NOT NULL,
    claimed_amount NUMERIC(14, 2) NOT NULL
);

CREATE TABLE bill_mb_item_mappings (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    bill_item_id UUID NOT NULL REFERENCES bill_items(id) ON DELETE CASCADE,
    mb_entry_id UUID NOT NULL REFERENCES mb_entries(id) ON DELETE CASCADE,
    contributing_quantity NUMERIC(12, 3) NOT NULL,
    contributing_amount NUMERIC(14, 2) NOT NULL,
    reconciliation_notes TEXT
);
CREATE INDEX idx_bill_mb_map ON bill_mb_item_mappings (bill_item_id, mb_entry_id);

CREATE TABLE payment_vouchers (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    bill_id UUID NOT NULL REFERENCES milestone_bills(id) ON DELETE CASCADE,
    evidence_record_id UUID REFERENCES evidence_records(id),
    voucher_number VARCHAR(64) UNIQUE NOT NULL,
    pfms_ref_number VARCHAR(64),
    amount_paid NUMERIC(14, 2) NOT NULL,
    payment_date DATE NOT NULL
);

-- =========================================================================
-- 6. EVIDENCE PHOTOGRAPHS (Decoupled Evaluation)
-- =========================================================================

CREATE TABLE project_photos (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    evidence_record_id UUID UNIQUE NOT NULL REFERENCES evidence_records(id) ON DELETE CASCADE,
    project_id UUID NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    bill_id UUID REFERENCES milestone_bills(id),
    claimed_construction_stage VARCHAR(32) NOT NULL,
    
    -- Track A: Metadata Consistency Checks (Not proof of authenticity)
    exif_latitude DOUBLE PRECISION,
    exif_longitude DOUBLE PRECISION,
    exif_capture_timestamp TIMESTAMP WITH TIME ZONE,
    camera_model_sanitized VARCHAR(64),
    perceptual_hash VARCHAR(64),
    geodetic_distance_meters DOUBLE PRECISION,
    is_recycled_hash BOOLEAN DEFAULT FALSE,
    is_timestamp_contradictory BOOLEAN DEFAULT FALSE,
    metadata_consistency_score NUMERIC(5, 2) DEFAULT 0.00,

    -- Track B: Visual Construction-Stage Classification
    cv_predicted_stage VARCHAR(32),
    cv_confidence NUMERIC(4, 3),
    is_stage_mismatch BOOLEAN DEFAULT FALSE,
    stage_classification_score NUMERIC(5, 2) DEFAULT 0.00,

    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_project_photos_phash ON project_photos (perceptual_hash);

-- =========================================================================
-- 7. INDEPENDENT FIELD INSPECTION LAYER (Independent 1:N on Projects)
-- =========================================================================

CREATE TABLE field_inspection_reports (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id UUID NOT NULL REFERENCES projects(id) ON DELETE CASCADE, -- Independent 1:N on Project
    inspecting_officer_ref VARCHAR(128) NOT NULL,
    officer_designation VARCHAR(64) NOT NULL,
    inspection_date DATE NOT NULL,
    observed_physical_stage VARCHAR(32) NOT NULL,
    measurement_verification_status VARCHAR(32) NOT NULL,
    inspection_remarks TEXT NOT NULL,
    disposition VARCHAR(32) NOT NULL, -- 'ANOMALY_CONFIRMED', 'NORMAL_EXPLAINED', 'DATA_ENTRY_CORRECTED', 'ROUTINE_INSPECTION'
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_field_inspections_proj ON field_inspection_reports (project_id, inspection_date DESC);

-- =========================================================================
-- 8. 1:N HISTORICAL RISK ASSESSMENTS & FINDING ATTRIBUTION
-- =========================================================================

CREATE TABLE project_risk_assessments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id UUID NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    assessment_timestamp TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    model_version VARCHAR(32) NOT NULL,
    
    -- Verification-Priority Score: Nullable when no engines evaluated [0.00 - 100.00]
    verification_priority_score NUMERIC(5, 2), -- NULL when E is empty; bounded [0.00 - 100.00] when E != empty
    priority_level VARCHAR(32) NOT NULL, -- 'LOW', 'MODERATE', 'HIGH', 'CRITICAL', 'NOT_EVALUATED'
    data_completeness_index NUMERIC(4, 3) NOT NULL, -- Completeness ratio [0.000 - 1.000]
    completeness_status VARCHAR(64) NOT NULL, -- 'COMPLETE_EVALUATION', 'INSUFFICIENT_EVIDENCE_FIELD_VERIFICATION_RECOMMENDED'

    primary_risk_factors JSONB NOT NULL,
    suggested_field_checkpoints JSONB NOT NULL
);
CREATE INDEX idx_risk_assessments_proj ON project_risk_assessments (project_id, assessment_timestamp DESC);

-- Explicit Junction Table: Associating 1 Risk Assessment with 0..N Field Inspection Reports
CREATE TABLE risk_assessment_inspection_mappings (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    risk_assessment_id UUID NOT NULL REFERENCES project_risk_assessments(id) ON DELETE CASCADE,
    inspection_report_id UUID NOT NULL REFERENCES field_inspection_reports(id) ON DELETE CASCADE,
    association_role VARCHAR(64) NOT NULL DEFAULT 'PRIOR_GROUND_CONTEXT', -- 'PRIOR_GROUND_CONTEXT', 'POST_ASSESSMENT_AUDIT_VERIFICATION'
    associated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_assessment_inspection_map ON risk_assessment_inspection_mappings (risk_assessment_id, inspection_report_id);

CREATE TABLE engine_assessment_results (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    risk_assessment_id UUID NOT NULL REFERENCES project_risk_assessments(id) ON DELETE CASCADE,
    engine_name VARCHAR(64) NOT NULL, -- 'COST_ANOMALY', 'NLP_GIS_DEDUPLICATION', 'DELAY_PREDICTION', 'PROGRESS_SPEND', 'VISUAL_EVIDENCE'
    status VARCHAR(32) NOT NULL, -- 'EVALUATED', 'UNAVAILABLE', 'INSUFFICIENT_DATA', 'FAILED'
    score NUMERIC(5, 2), -- Pure anomaly component score [0.00 - 100.00], NULL if status != EVALUATED
    confidence NUMERIC(4, 3), -- Heuristic synthetic confidence estimate, NULL if status != EVALUATED
    limitations TEXT,
    engine_metadata JSONB
);

-- Strictly Typed Finding References
CREATE TABLE finding_evidence_references (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    engine_result_id UUID NOT NULL REFERENCES engine_assessment_results(id) ON DELETE CASCADE,
    evidence_record_id UUID NOT NULL REFERENCES evidence_records(id) ON DELETE CASCADE,
    finding_role VARCHAR(64) NOT NULL -- 'PRIMARY_DISCREPANCY', 'SUPPORTING_BASELINE'
);

CREATE TABLE finding_project_references (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    engine_result_id UUID NOT NULL REFERENCES engine_assessment_results(id) ON DELETE CASCADE,
    candidate_project_id UUID NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    finding_role VARCHAR(64) NOT NULL -- 'DUPLICATE_CANDIDATE', 'OVERLAPPING_SPATIAL_NEIGHBOR'
);

-- Polymorphic Record Reference Table (Validated at Application Service Layer)
-- NOTE: Because target entities span separate tables (contractor_records, work_orders, sanction_orders),
-- database-level foreign key constraints cannot be applied to polymorphic source_record_id.
-- Referential integrity is strictly enforced at the Spring Boot layer (RecordReferenceValidator)
-- prior to transaction commit, verifying that source_record_id exists in the table matching source_record_type.
CREATE TABLE finding_record_references (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    engine_result_id UUID NOT NULL REFERENCES engine_assessment_results(id) ON DELETE CASCADE,
    source_record_type VARCHAR(64) NOT NULL, -- 'CONTRACTOR_RECORD', 'WORK_ORDER', 'SANCTION_ORDER', 'IMPLEMENTING_AGENCY'
    source_record_id UUID NOT NULL, -- Validated by application service against specific target entity
    finding_role VARCHAR(64) NOT NULL -- 'OVERCOMMITTED_CONTRACTOR', 'AWARD_DELAY', 'AGENCY_BOTTLENECK'
);

CREATE TABLE audit_events (
    id BIGSERIAL PRIMARY KEY,
    actor_id VARCHAR(128) NOT NULL,
    role VARCHAR(32) NOT NULL,
    action VARCHAR(64) NOT NULL,
    target_entity VARCHAR(64) NOT NULL,
    target_id UUID NOT NULL,
    previous_state JSONB,
    new_state JSONB,
    client_ip VARCHAR(64),
    timestamp TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);
```

---

### 2.2 Backend Integrity Validation Protocol for Polymorphic Supporting Records (`supportingRecordRefs`)

Because finding records can link to distinct domain tables (`contractor_records`, `work_orders`, `sanction_orders`, `implementing_agencies`), the database stores `source_record_id` as a generic `UUID` and `source_record_type` as a `VARCHAR(64)` in `finding_record_references`. 

> [!IMPORTANT]
> **No Automatic Foreign-Key Enforcement**: Standard relational database foreign keys cannot automatically enforce referential integrity across multiple distinct tables for a polymorphic UUID column. Database-level constraints alone cannot prevent orphaned UUIDs or type-target mismatches.

To guarantee referential integrity and prevent cross-project contamination, referential validation is strictly enforced at the Spring Boot application service layer (`RecordReferenceValidator`) prior to transaction commit according to the following four-stage protocol:

1. **Explicit Type Allowlist Validation (`source_record_type`)**:
   - The `source_record_type` string is validated against an immutable backend enum allowlist:
     - `CONTRACTOR_RECORD` (maps to `contractor_records`)
     - `WORK_ORDER` (maps to `work_orders`)
     - `SANCTION_ORDER` (maps to `sanction_orders`)
     - `IMPLEMENTING_AGENCY` (maps to `implementing_agencies`)
   - Any unlisted, malformed, or deprecated record type is rejected immediately with an `InvalidRecordReferenceException` (HTTP 422 Unprocessable Entity).

2. **Entity Existence Verification (`source_record_id`)**:
   - The backend routes the `source_record_id` (UUID) to the corresponding JPA repository determined by the validated `source_record_type`:
     - `CONTRACTOR_RECORD` $\rightarrow$ `ContractorRecordRepository.findById(id)`
     - `WORK_ORDER` $\rightarrow$ `WorkOrderRepository.findById(id)`
     - `SANCTION_ORDER` $\rightarrow$ `SanctionOrderRepository.findById(id)`
     - `IMPLEMENTING_AGENCY` $\rightarrow$ `ImplementingAgencyRepository.findById(id)`
   - If no active entity exists matching the UUID in the designated target table, transaction commit is aborted.

3. **Project & Assessment Context Ownership Validation**:
   - Target entities that are project-scoped (`work_orders`, `sanction_orders`) MUST match the `project_id` of the parent `project_risk_assessments` record being committed.
   - Contractor entities (`contractor_records`) MUST either be directly bound to a work order of the project or recorded under an official performance observation linked to that project.
   - Cross-project leakage (associating a contractor record or work order from District A with an assessment for a project in District B) is rejected as a context integrity violation.

4. **Audit & Finding Role Coherence**:
   - The `finding_role` (e.g. `OVERCOMMITTED_CONTRACTOR`, `AWARD_DELAY`, `AGENCY_BOTTLENECK`) is validated for semantic coherence with `source_record_type`. For example, `OVERCOMMITTED_CONTRACTOR` is only valid when `source_record_type == 'CONTRACTOR_RECORD'`.
   - Every successfully validated polymorphic association is written to `finding_record_references` alongside an immutable entry in `audit_events`.

---

## 3. Scoring Architecture & Mathematical Definition

### 3.1 Normalized Engine Weights
The system defines normalized weights for the five analytical engines whose total equals exactly $1.00$:
- $w_1 = 0.20$ : Granular Cost Anomaly Detection Engine
- $w_2 = 0.25$ : NLP + GIS Duplicate / Similar Project Detection Engine
- $w_3 = 0.15$ : Delay Prediction Engine
- $w_4 = 0.20$ : Progress-Expenditure Consistency Engine
- $w_5 = 0.20$ : Decoupled Visual Evidence Analysis Engine
$$\sum_{i=1}^{5} w_i = 0.20 + 0.25 + 0.15 + 0.20 + 0.20 = 1.00$$

Every individual engine score $S_i$ is bounded within $[0.0, 100.0]$ points.

### 3.2 Response Validity States & Implementation Availability
Every engine returns one of four explicit execution states:
- `EVALUATED`: Input evidence was sufficient, valid, and successfully analyzed.
- `UNAVAILABLE`: Engine or model is not implemented, offline, or unavailable for execution.
- `INSUFFICIENT_DATA`: Engine is implemented and active, but mandatory evidence required by this engine is missing from local records (e.g. no MB folios uploaded, no photos submitted).
- `FAILED`: Engine encountered an unhandled execution error or infrastructure failure during processing. **FAILED is strictly distinguished from missing evidence: it is never converted into INSUFFICIENT_DATA, is excluded from the evidence-completeness denominator, and is preserved in diagnostic outputs.**

Let $A \subseteq \{1, 2, 3, 4, 5\}$ denote the subset of engines that are active/implemented to evaluate evidence (i.e. status $\in \{\text{'EVALUATED'}, \text{'INSUFFICIENT\_DATA'}\}$). Note that $A$ excludes both `UNAVAILABLE` and `FAILED` engines.
Let $E \subseteq A$ denote the subset of engines returning `status = 'EVALUATED'` with a non-null score.

### 3.3 Data Completeness Index ($C_{data}$) Normalization & Separation from Engine Availability
Evidence completeness is strictly decoupled from engine implementation availability:

1. **If no engines are implemented or available to evaluate evidence** ($A = \emptyset$, e.g. Phase 1 scaffolding stubs):
   - `dataCompletenessIndex`: `null`
   - `completenessStatus`: `NOT_ASSESSED`
   - `verificationPriorityScore`: `null`
   - `priorityLevel`: `NOT_EVALUATED`
   *(Do NOT calculate Data Completeness Index as 0.0 or report insufficient evidence when engines are simply unimplemented).*

2. **If at least one engine is active and implemented to evaluate evidence** ($A \neq \emptyset$):
   The Data Completeness Index is calculated as the normalized ratio of weights for engines with sufficient evidence over all implemented/evaluable engines:
   $$C_{data} = \frac{\sum_{i \in E} w_i}{\sum_{i \in A} w_i} \quad \in [0.0, 1.0]$$

   - If $E = \emptyset$ (all evaluable engines lacked mandatory input evidence):
     - `dataCompletenessIndex`: `0.0`
     - `completenessStatus`: `INSUFFICIENT_EVIDENCE_FIELD_VERIFICATION_RECOMMENDED`
   - If $E \neq \emptyset$:
     - If $C_{data} \ge 0.60$: `completenessStatus`: `COMPLETE_EVALUATION`
     - If $C_{data} < 0.60$: `completenessStatus`: `INSUFFICIENT_EVIDENCE_FIELD_VERIFICATION_RECOMMENDED`
   *(Original five global normalized weights $w_i$ are strictly preserved; unimplemented engines in $A^c$ never penalize $C_{data}$).*

### 3.4 Exact Verification-Priority Score Equation
The **Verification-Priority Score ($V$)** is a nullable scalar metric expressed in priority points $[0.0, 100.0]$:

1. **If no engines were successfully evaluated** ($E = \emptyset$):
   - `verificationPriorityScore`: `null`
   - `priorityLevel`: `NOT_EVALUATED`
   - If $A = \emptyset$: `dataCompletenessIndex: null`, `completenessStatus: NOT_ASSESSED`
   - If $A \neq \emptyset$: `dataCompletenessIndex: 0.0`, `completenessStatus: INSUFFICIENT_EVIDENCE_FIELD_VERIFICATION_RECOMMENDED`
   *(Do NOT assign or display a numeric anomaly score. The UI displays "Not evaluated", never "0" or "Low Risk").*

2. **If at least one engine was evaluated** ($E \neq \emptyset$):
   $$V = \min\left(100.0, \max\left(0.0, \frac{\sum_{i \in E} w_i \cdot S_i}{\sum_{i \in E} w_i} + \sum_{k} \delta_{critical, k}\right)\right)$$
   - `priorityLevel` is assigned based on $V$:
     - $V \in [0.0, 29.99]$: `LOW`
     - $V \in [30.0, 59.99]$: `MODERATE`
     - $V \in [60.0, 79.99]$: `HIGH`
     - $V \in [80.0, 100.0]$: `CRITICAL`

Where:
- $\frac{\sum_{i \in E} w_i \cdot S_i}{\sum_{i \in E} w_i}$ is the normalized, weight-adjusted mean of evaluated anomaly scores (bounded in $[0.0, 100.0]$ points).
- $\delta_{critical, k}$ represents bounded additive penalty adjustments (in points $\in [0.0, 100.0]$) triggered by deterministic integrity violations (e.g., $+25.0$ points when a site photo's perceptual hash matches an unrelated project's image across different work codes).
- The outer clamping functions $\min(100.0, \max(0.0, \dots))$ mathematically guarantee that the final score $V$ is **always strictly bounded between $0.0$ and $100.0$**.
- **Separation of Missing Evidence**: Missing evidence never silently adds an artificial data-deficiency penalty to $V$, nor does it treat missing engines as zero anomaly risk ($S_i = 0$). Un-evaluated engines are omitted from the denominator normalization $\sum_{i \in E} w_i$, and missing evidence is monitored entirely through $C_{data}$.

### 3.5 Frontend Display Guidance
- If `verificationPriorityScore` is `null` (and `priorityLevel == 'NOT_EVALUATED'`):
  - Score badge displays: **"Not evaluated"** (Neutral Grey).
  - Completeness badge displays: **"Insufficient Evidence — Field Verification Recommended"** (Warning Yellow/Orange).
  - Tooltip: *"No analytical engines had sufficient evidence to evaluate anomalies. Physical field audit recommended."*
  - **Never display a score of "0" or classify the project as "Low Risk"**.

---

## 4. Final Inter-Service API Contract Outline (Spring Boot $\leftrightarrow$ FastAPI)

### 4.1 Endpoint: `POST /api/v1/ai/assess-project`

#### Request Payload (Spring Boot $\rightarrow$ FastAPI)
```json
{
  "assessmentContext": {
    "projectId": "8b9e67d2-45e1-4cfa-81a2-3f5f3e2b109a",
    "workCode": "MPLADS-2024-VNS-0042",
    "triggerType": "RUNNING_BILL_SUBMISSION",
    "modelVersion": "1.0.0-synthetic-baseline"
  },
  "projectMaster": {
    "title": "Construction of CC Road and side drain from Main Chowk to Panchayat Bhavan",
    "description": "500 meter concrete road with M20 grade mix and RCC box drain in village Baragaon",
    "workCategory": "ROADS",
    "district": "Varanasi",
    "state": "Uttar Pradesh",
    "coordinates": {
      "latitude": 25.3176,
      "longitude": 82.9739,
      "locationPrecision": "EXACT_GPS"
    },
    "proximityThresholdsMeters": {
      "strictPoint": 50,
      "clusterBuffer": 100,
      "neighborhoodBuffer": 250
    }
  },
  "financials": {
    "sanctionedAmount": 1500000.00,
    "cumulativeExpenditure": 1200000.00,
    "latestBillClaimedAmount": 450000.00,
    "claimedMilestonePct": 80.00
  },
  "costAnalysisItems": [
    {
      "evidenceRef": "ev-mb-entry-101",
      "sorItemCode": "PWD-ROAD-CC-04",
      "normalizedDescription": "Cement Concrete 1:2:4 M20 grade nominal mix",
      "specificationGrade": "M20_CONCRETE",
      "sorEditionYear": 2022,
      "quantity": 320.50,
      "unitOfMeasure": "cum",
      "claimedRate": 5800.00,
      "region": "Varanasi_Plain",
      "peerGroupStatistics": {
        "sampleCount": 142,
        "meanRate": 4920.00,
        "stdDevRate": 310.50,
        "medianRate": 4890.00,
        "p25Rate": 4710.00,
        "p75Rate": 5080.00,
        "ratePeriod": "2024-2025",
        "selectionCriteria": "Exact item_code + M20_CONCRETE + cum + Varanasi_Plain + SoR-2022",
        "confidenceLimitation": "Robust peer group (>100 samples in district cohort)"
      }
    }
  ],
  "duplicateCandidateProjects": [
    {
      "candidateProjectId": "proj-9021-d",
      "workCode": "MPLADS-2022-VNS-0118",
      "title": "Pavement of CC road near Baragaon Panchayat Ghar",
      "description": "350m concrete road work near Panchayat Ghar Baragaon",
      "workCategory": "ROADS",
      "coordinates": {
        "latitude": 25.3180,
        "longitude": 82.9741,
        "locationPrecision": "EXACT_GPS"
      },
      "sanctionYear": 2022,
      "evidenceRefs": ["ev-mb-entry-old-88"]
    }
  ],
  "timeline": {
    "sanctionDate": "2025-06-10",
    "stipulatedCompletionDate": "2026-03-31",
    "evaluationDate": "2026-11-12",
    "daysElapsed": 520,
    "totalAllocatedDays": 294
  },
  "reportedContractorRecord": {
    "contractorRef": "ven-rec-8821",
    "reportedActiveConcurrentProjects": 9,
    "historicalAverageDelayDays": 45.2,
    "recordedDefectNotices": 2
  },
  "photoEvidence": [
    {
      "evidenceRef": "ev-photo-301",
      "claimedStage": "SUPERSTRUCTURE",
      "pHash": "d8b3c4e2a1f09e8b",
      "exif": {
        "latitude": 25.3181,
        "longitude": 82.9742,
        "captureTimestamp": "2026-10-16T11:20:00Z"
      },
      "secureStreamToken": "tok_sec_stream_78a19bc34e01"
    }
  ]
}
```

#### Response Payload A: At Least One Engine Evaluated ($E \neq \emptyset$)
```json
{
  "assessmentSummary": {
    "projectId": "8b9e67d2-45e1-4cfa-81a2-3f5f3e2b109a",
    "verificationPriorityScore": 76.50,
    "priorityLevel": "HIGH",
    "dataCompletenessIndex": 1.00,
    "completenessStatus": "COMPLETE_EVALUATION",
    "evaluatedAt": "2026-11-12T01:30:00Z",
    "modelVersion": "1.0.0-synthetic-baseline",
    "disclaimer": "Illustrative synthetic assessment. Verification priority recommendation only; not a finding of fraud or guilt."
  },
  "engineResults": {
    "costAnomaly": {
      "status": "EVALUATED",
      "score": 62.0,
      "confidence": 0.94,
      "confidenceNote": "Illustrative/heuristic confidence estimate for synthetic testing.",
      "limitations": "Peer group statistical sample count is 142. Claimed rate is +2.83 Z-score above cohort mean.",
      "supportingEvidenceRefs": ["ev-mb-entry-101"],
      "supportingProjectRefs": [],
      "supportingRecordRefs": []
    },
    "duplicateRisk": {
      "status": "EVALUATED",
      "score": 42.0,
      "confidence": 0.88,
      "confidenceNote": "Illustrative/heuristic confidence estimate for synthetic testing.",
      "limitations": "Candidate proj-9021-d is 52m away with 0.81 S-BERT semantic similarity.",
      "supportingEvidenceRefs": [],
      "supportingProjectRefs": ["proj-9021-d"],
      "supportingRecordRefs": []
    },
    "delayRisk": {
      "status": "EVALUATED",
      "score": 82.5,
      "confidence": 0.85,
      "confidenceNote": "Illustrative/heuristic confidence estimate for synthetic testing.",
      "limitations": "Contractor holds 9 concurrent works; 226 days past stipulated deadline.",
      "supportingEvidenceRefs": [],
      "supportingProjectRefs": [],
      "supportingRecordRefs": ["ven-rec-8821"]
    },
    "progressSpendDivergence": {
      "status": "EVALUATED",
      "score": 78.0,
      "confidence": 0.90,
      "confidenceNote": "Illustrative/heuristic confidence estimate for synthetic testing.",
      "limitations": "Financial burn rate is 80%, but verified MB volume is 54%.",
      "supportingEvidenceRefs": ["ev-mb-entry-101"],
      "supportingProjectRefs": [],
      "supportingRecordRefs": []
    },
    "visualEvidence": {
      "status": "EVALUATED",
      "score": 85.0,
      "confidence": 0.91,
      "confidenceNote": "Illustrative/heuristic confidence estimate for synthetic testing.",
      "limitations": "Track A metadata consistent with project location; Track B classifies stream image as Excavation/Plinth (claimed: Superstructure). Note: EXIF checks are metadata consistency checks, not proof of authenticity.",
      "trackAMetadataConsistencyScore": 20.0,
      "trackBStageClassificationScore": 90.0,
      "supportingEvidenceRefs": ["ev-photo-301"],
      "supportingProjectRefs": [],
      "supportingRecordRefs": []
    }
  },
  "crossEvidenceTriangulation": {
    "isMbExpenditureSynchronized": false,
    "isVisualStageConsistent": false,
    "isGeotagWithinTolerance": true,
    "duplicateSpatialFound": true
  },
  "explainability": {
    "primaryRiskDrivers": [
      {
        "factor": "Visual Stage Discrepancy",
        "impact": "+28.5 pts",
        "description": "Claimed milestone is 80% (Superstructure), but evidence photo ev-photo-301 is classified as Excavation/Plinth with 91.2% confidence.",
        "supportingEvidenceRefs": ["ev-photo-301"],
        "supportingProjectRefs": [],
        "supportingRecordRefs": []
      },
      {
        "factor": "Progress-Spend Divergence",
        "impact": "+24.0 pts",
        "description": "80% of sanctioned outlay disbursed, but ground MB measurements in ev-mb-entry-101 account for only 54% estimated work volume.",
        "supportingEvidenceRefs": ["ev-mb-entry-101"],
        "supportingProjectRefs": [],
        "supportingRecordRefs": []
      },
      {
        "factor": "Schedule Slippage Risk",
        "impact": "+16.5 pts",
        "description": "Project is 226 days past stipulated deadline with active contractor record ven-rec-8821 managing 9 concurrent works.",
        "supportingEvidenceRefs": [],
        "supportingProjectRefs": [],
        "supportingRecordRefs": ["ven-rec-8821"]
      }
    ],
    "suggestedFieldCheckpoints": [
      {
        "checkpoint": "Physically measure thickness and cross-section of CC road from chainage 0m to 500m.",
        "targetEvidenceRef": "ev-mb-entry-101"
      },
      {
        "checkpoint": "Verify whether side drain reinforcement has been placed as per MB folio reference.",
        "targetEvidenceRef": "ev-mb-entry-101"
      },
      {
        "checkpoint": "Inspect date and MPLADS funding inscription on public display board.",
        "targetEvidenceRef": "ev-photo-301"
      }
    ]
  }
}
```

#### Response Payload B: No Engines Evaluated ($E = \emptyset$, Missing Evidence Scenario)
```json
{
  "assessmentSummary": {
    "projectId": "8b9e67d2-45e1-4cfa-81a2-3f5f3e2b109a",
    "verificationPriorityScore": null,
    "priorityLevel": "NOT_EVALUATED",
    "dataCompletenessIndex": 0.00,
    "completenessStatus": "INSUFFICIENT_EVIDENCE_FIELD_VERIFICATION_RECOMMENDED",
    "evaluatedAt": "2026-11-12T01:30:00Z",
    "modelVersion": "1.0.0-synthetic-baseline",
    "disclaimer": "No engines evaluated due to absence of verifiable records. VerificationPriorityScore is null ('Not evaluated'); this does NOT indicate Low Risk."
  },
  "engineResults": {
    "costAnomaly": {
      "status": "INSUFFICIENT_DATA",
      "score": null,
      "confidence": null,
      "limitations": "No itemized Measurement Book records or peer-group rate distributions available.",
      "supportingEvidenceRefs": [],
      "supportingProjectRefs": [],
      "supportingRecordRefs": []
    },
    "duplicateRisk": {
      "status": "INSUFFICIENT_DATA",
      "score": null,
      "confidence": null,
      "limitations": "No geographic coordinates or candidate project descriptions available.",
      "supportingEvidenceRefs": [],
      "supportingProjectRefs": [],
      "supportingRecordRefs": []
    },
    "delayRisk": {
      "status": "INSUFFICIENT_DATA",
      "score": null,
      "confidence": null,
      "limitations": "Stipulated schedule or contractor workload data missing.",
      "supportingEvidenceRefs": [],
      "supportingProjectRefs": [],
      "supportingRecordRefs": []
    },
    "progressSpendDivergence": {
      "status": "INSUFFICIENT_DATA",
      "score": null,
      "confidence": null,
      "limitations": "No billing vouchers or physical milestone percentages recorded.",
      "supportingEvidenceRefs": [],
      "supportingProjectRefs": [],
      "supportingRecordRefs": []
    },
    "visualEvidence": {
      "status": "INSUFFICIENT_DATA",
      "score": null,
      "confidence": null,
      "limitations": "No site photographs uploaded for this project.",
      "supportingEvidenceRefs": [],
      "supportingProjectRefs": [],
      "supportingRecordRefs": []
    }
  },
  "crossEvidenceTriangulation": {
    "isMbExpenditureSynchronized": null,
    "isVisualStageConsistent": null,
    "isGeotagWithinTolerance": null,
    "duplicateSpatialFound": null
  },
  "explainability": {
    "primaryRiskDrivers": [
      {
        "factor": "Total Absence of Verifiable Field Evidence",
        "impact": "Unassessed",
        "description": "Zero analytical engines could be evaluated due to lack of MB entries, vouchers, and photos. Field inspection is urgently recommended to verify ground reality.",
        "supportingEvidenceRefs": [],
        "supportingProjectRefs": [],
        "supportingRecordRefs": []
      }
    ],
    "suggestedFieldCheckpoints": [
      {
        "checkpoint": "Conduct initial physical site audit to establish whether work has commenced.",
        "targetEvidenceRef": null
      },
      {
        "checkpoint": "Demand physical Measurement Book register from custodian Junior Engineer.",
        "targetEvidenceRef": null
      }
    ]
  }
}
```
