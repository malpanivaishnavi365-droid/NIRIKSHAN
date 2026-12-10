-- ==============================================================================
-- NIRIKSHAN V3: Public Citizen Portal Enhancements
-- Jan Aavashyakta (Citizen Development Request Board),
-- Separate Citizen Ground Observations, Public Verification Status,
-- and Asset Handover Information.
--
-- NON-DESTRUCTIVE: Strictly creates new tables and indexes without altering V1/V2.
-- ==============================================================================

-- 1. Jan Aavashyakta: Citizen Development Requests
CREATE TABLE IF NOT EXISTS citizen_development_requests (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    reference_id VARCHAR(64) NOT NULL UNIQUE,
    tracking_token_hash VARCHAR(64) NOT NULL,
    title VARCHAR(300) NOT NULL,
    category VARCHAR(64) NOT NULL,
    state VARCHAR(100) NOT NULL,
    district VARCHAR(100) NOT NULL,
    block_taluka VARCHAR(100),
    gram_panchayat VARCHAR(150),
    village_locality VARCHAR(150) NOT NULL,
    description TEXT NOT NULL,
    reason_for_need TEXT NOT NULL,
    estimated_people_affected INTEGER,
    latitude NUMERIC(9, 6),
    longitude NUMERIC(9, 6),
    citizen_name_private VARCHAR(150),
    citizen_contact_private VARCHAR(150),
    consent_given BOOLEAN NOT NULL DEFAULT FALSE,
    status VARCHAR(64) NOT NULL DEFAULT 'SUBMITTED',
    moderation_status VARCHAR(32) NOT NULL DEFAULT 'PENDING_MODERATION',
    eligibility_status VARCHAR(64) NOT NULL DEFAULT 'NOT_ASSESSED',
    support_count INTEGER NOT NULL DEFAULT 0,
    official_mp_recommendation_ref VARCHAR(120),
    official_sanction_order_id UUID REFERENCES sanction_orders(id),
    linked_project_id UUID REFERENCES projects(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_cdr_district_status
    ON citizen_development_requests (district, status);
CREATE INDEX IF NOT EXISTS idx_cdr_moderation_created
    ON citizen_development_requests (moderation_status, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_cdr_category
    ON citizen_development_requests (category);

-- 2. Request Attachments
CREATE TABLE IF NOT EXISTS request_attachments (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    request_id UUID NOT NULL REFERENCES citizen_development_requests(id) ON DELETE CASCADE,
    attachment_type VARCHAR(32) NOT NULL,
    original_filename VARCHAR(255) NOT NULL,
    storage_uri VARCHAR(1000) NOT NULL,
    mime_type VARCHAR(100) NOT NULL,
    file_size_bytes BIGINT NOT NULL,
    sha256_hash VARCHAR(64) NOT NULL,
    moderation_status VARCHAR(32) NOT NULL DEFAULT 'PENDING_MODERATION',
    uploaded_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_req_attach_request_id
    ON request_attachments (request_id);

-- 3. Community Support (Duplicate Prevention via Unique Constraint)
CREATE TABLE IF NOT EXISTS request_supports (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    request_id UUID NOT NULL REFERENCES citizen_development_requests(id) ON DELETE CASCADE,
    supporter_fingerprint_hash VARCHAR(64) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_request_supporter UNIQUE (request_id, supporter_fingerprint_hash)
);

CREATE INDEX IF NOT EXISTS idx_req_supports_request_id
    ON request_supports (request_id);

-- 4. Request Status History
CREATE TABLE IF NOT EXISTS request_status_history (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    request_id UUID NOT NULL REFERENCES citizen_development_requests(id) ON DELETE CASCADE,
    previous_status VARCHAR(64),
    new_status VARCHAR(64) NOT NULL,
    changed_by_actor VARCHAR(150) NOT NULL,
    changed_by_role VARCHAR(64) NOT NULL,
    reason TEXT,
    changed_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_req_history_request_changed
    ON request_status_history (request_id, changed_at DESC);

-- 5. Request Reviews (Authorized Officers)
CREATE TABLE IF NOT EXISTS request_reviews (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    request_id UUID NOT NULL REFERENCES citizen_development_requests(id) ON DELETE CASCADE,
    reviewer_id VARCHAR(150) NOT NULL,
    reviewer_role VARCHAR(64) NOT NULL,
    reviewer_district VARCHAR(100),
    decision VARCHAR(64) NOT NULL,
    eligibility_note TEXT,
    decision_reason TEXT NOT NULL,
    clarification_prompt TEXT,
    forwarded_to_authority VARCHAR(200),
    reviewed_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_req_reviews_request_id
    ON request_reviews (request_id, reviewed_at DESC);

-- 6. Request Field Verifications
CREATE TABLE IF NOT EXISTS request_verifications (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    request_id UUID NOT NULL REFERENCES citizen_development_requests(id) ON DELETE CASCADE,
    verifier_id VARCHAR(150) NOT NULL,
    verifier_role VARCHAR(64) NOT NULL,
    verification_outcome VARCHAR(64) NOT NULL,
    site_notes TEXT NOT NULL,
    verified_latitude NUMERIC(9, 6),
    verified_longitude NUMERIC(9, 6),
    verified_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_req_verifications_request_id
    ON request_verifications (request_id, verified_at DESC);

-- 7. Citizen Ground Observations (Strictly Separate from Jan Aavashyakta)
CREATE TABLE IF NOT EXISTS citizen_observations (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    reference_id VARCHAR(64) NOT NULL UNIQUE,
    project_id UUID NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    observation_category VARCHAR(64) NOT NULL,
    description TEXT NOT NULL,
    citizen_contact_private VARCHAR(150),
    status VARCHAR(64) NOT NULL DEFAULT 'SUBMITTED',
    moderation_status VARCHAR(32) NOT NULL DEFAULT 'PENDING_MODERATION',
    reviewer_note_private TEXT,
    reviewed_by_actor VARCHAR(150),
    reviewed_at TIMESTAMPTZ,
    submitted_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_obs_project_status
    ON citizen_observations (project_id, status);
CREATE INDEX IF NOT EXISTS idx_obs_moderation_submitted
    ON citizen_observations (moderation_status, submitted_at DESC);

-- 8. Observation Attachments
CREATE TABLE IF NOT EXISTS observation_attachments (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    observation_id UUID NOT NULL REFERENCES citizen_observations(id) ON DELETE CASCADE,
    original_filename VARCHAR(255) NOT NULL,
    storage_uri VARCHAR(1000) NOT NULL,
    mime_type VARCHAR(100) NOT NULL,
    file_size_bytes BIGINT NOT NULL,
    sha256_hash VARCHAR(64) NOT NULL,
    moderation_status VARCHAR(32) NOT NULL DEFAULT 'PENDING_MODERATION',
    uploaded_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_obs_attach_obs_id
    ON observation_attachments (observation_id);

-- 9. Public Verification Status Projection
CREATE TABLE IF NOT EXISTS project_public_verifications (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    project_id UUID NOT NULL UNIQUE REFERENCES projects(id) ON DELETE CASCADE,
    verification_label VARCHAR(64) NOT NULL,
    source_system VARCHAR(120) NOT NULL,
    last_updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    verification_date DATE,
    authorized_inspection_id UUID REFERENCES field_inspection_reports(id),
    public_summary TEXT
);

-- 10. Asset Handover & Maintenance Information
CREATE TABLE IF NOT EXISTS asset_handover_information (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    project_id UUID NOT NULL UNIQUE REFERENCES projects(id) ON DELETE CASCADE,
    asset_name VARCHAR(255),
    asset_type VARCHAR(100),
    implementing_agency_name VARCHAR(200),
    user_agency_name VARCHAR(200),
    handover_date DATE,
    asset_register_ref VARCHAR(120),
    maintenance_agency_name VARCHAR(200),
    maintenance_contact_public VARCHAR(255),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
