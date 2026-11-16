-- V1: Foundational Database Schema for NIRIKSHAN with PostGIS
CREATE EXTENSION IF NOT EXISTS postgis;
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

-- =========================================================================
-- 1. IMPORT PROVENANCE & OFFICIAL eSAKSHI IMPORTED RECORDS
-- =========================================================================

CREATE TABLE source_import_batches (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    source_system VARCHAR(64) NOT NULL DEFAULT 'eSAKSHI_EXPORT',
    batch_reference VARCHAR(128) NOT NULL,
    import_type VARCHAR(32) NOT NULL,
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
    source_entity_type VARCHAR(64) NOT NULL,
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
    house_type VARCHAR(32) NOT NULL,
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
    agency_type VARCHAR(64) NOT NULL,
    district VARCHAR(64) NOT NULL,
    state VARCHAR(64) NOT NULL
);

CREATE TABLE projects (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    source_record_ref UUID REFERENCES imported_source_records(id),
    work_code VARCHAR(64) UNIQUE NOT NULL,
    title TEXT NOT NULL,
    description TEXT,
    work_category VARCHAR(64) NOT NULL,
    constituency_id UUID NOT NULL REFERENCES constituencies(id),
    mp_id UUID NOT NULL REFERENCES members_of_parliament(id),
    district_authority_id UUID REFERENCES district_authorities(id),
    implementing_agency_id UUID REFERENCES implementing_agencies(id),
    
    location_geom GEOMETRY(Point, 4326) NOT NULL,
    location_precision VARCHAR(32) DEFAULT 'APPROXIMATE_VILLAGE_CENTROID',
    village_town VARCHAR(128),
    block_tehsil VARCHAR(128),
    district VARCHAR(64) NOT NULL,
    state VARCHAR(64) NOT NULL,

    estimated_cost NUMERIC(14, 2) NOT NULL,
    sanctioned_amount NUMERIC(14, 2) NOT NULL,
    cumulative_expenditure NUMERIC(14, 2) DEFAULT 0.00,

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
    observation_type VARCHAR(64) NOT NULL,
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
    evidence_type VARCHAR(64) NOT NULL,
    source_type VARCHAR(64) NOT NULL,
    source_reference_id VARCHAR(128),
    record_date DATE,
    ingestion_timestamp TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    recorder_actor_ref VARCHAR(128),
    document_reference_uri TEXT NOT NULL,
    sha256_hash VARCHAR(64),
    file_mime_type VARCHAR(64),
    file_size_bytes BIGINT,
    verification_status VARCHAR(32) NOT NULL DEFAULT 'UNVERIFIED',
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
    bill_type VARCHAR(32) NOT NULL,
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
    
    exif_latitude DOUBLE PRECISION,
    exif_longitude DOUBLE PRECISION,
    exif_capture_timestamp TIMESTAMP WITH TIME ZONE,
    camera_model_sanitized VARCHAR(64),
    perceptual_hash VARCHAR(64),
    geodetic_distance_meters DOUBLE PRECISION,
    is_recycled_hash BOOLEAN DEFAULT FALSE,
    is_timestamp_contradictory BOOLEAN DEFAULT FALSE,
    metadata_consistency_score NUMERIC(5, 2) DEFAULT 0.00,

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
    project_id UUID NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    inspecting_officer_ref VARCHAR(128) NOT NULL,
    officer_designation VARCHAR(64) NOT NULL,
    inspection_date DATE NOT NULL,
    observed_physical_stage VARCHAR(32) NOT NULL,
    measurement_verification_status VARCHAR(32) NOT NULL,
    inspection_remarks TEXT NOT NULL,
    disposition VARCHAR(32) NOT NULL,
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
    
    verification_priority_score NUMERIC(5, 2), -- Nullable when E is empty
    priority_level VARCHAR(32) NOT NULL,
    data_completeness_index NUMERIC(4, 3) NOT NULL,
    completeness_status VARCHAR(64) NOT NULL,

    primary_risk_factors JSONB NOT NULL,
    suggested_field_checkpoints JSONB NOT NULL
);
CREATE INDEX idx_risk_assessments_proj ON project_risk_assessments (project_id, assessment_timestamp DESC);

CREATE TABLE risk_assessment_inspection_mappings (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    risk_assessment_id UUID NOT NULL REFERENCES project_risk_assessments(id) ON DELETE CASCADE,
    inspection_report_id UUID NOT NULL REFERENCES field_inspection_reports(id) ON DELETE CASCADE,
    association_role VARCHAR(64) NOT NULL DEFAULT 'PRIOR_GROUND_CONTEXT',
    associated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_assessment_inspection_map ON risk_assessment_inspection_mappings (risk_assessment_id, inspection_report_id);

CREATE TABLE engine_assessment_results (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    risk_assessment_id UUID NOT NULL REFERENCES project_risk_assessments(id) ON DELETE CASCADE,
    engine_name VARCHAR(64) NOT NULL,
    status VARCHAR(32) NOT NULL,
    score NUMERIC(5, 2),
    confidence NUMERIC(4, 3),
    limitations TEXT,
    engine_metadata JSONB
);

CREATE TABLE finding_evidence_references (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    engine_result_id UUID NOT NULL REFERENCES engine_assessment_results(id) ON DELETE CASCADE,
    evidence_record_id UUID NOT NULL REFERENCES evidence_records(id) ON DELETE CASCADE,
    finding_role VARCHAR(64) NOT NULL
);

CREATE TABLE finding_project_references (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    engine_result_id UUID NOT NULL REFERENCES engine_assessment_results(id) ON DELETE CASCADE,
    candidate_project_id UUID NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    finding_role VARCHAR(64) NOT NULL
);

CREATE TABLE finding_record_references (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    engine_result_id UUID NOT NULL REFERENCES engine_assessment_results(id) ON DELETE CASCADE,
    source_record_type VARCHAR(64) NOT NULL,
    source_record_id UUID NOT NULL,
    finding_role VARCHAR(64) NOT NULL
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
