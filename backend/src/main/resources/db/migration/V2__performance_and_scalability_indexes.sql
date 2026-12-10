-- ==============================================================================
-- NIRIKSHAN V2 Additive Performance & 1,000 Concurrent User Scalability Indexes
--
-- PURPOSE:
-- Accelerates critical read paths identified for high-concurrency workloads:
-- 1. Composite lookup on projects by jurisdiction (state, district, status) for
--    district reviewer and state analyst filtered queries.
-- 2. Covering/deterministic index on assessment history and latest assessment
--    lookups by project_id and assessment_timestamp DESC.
-- 3. Foreign key join acceleration on bills, mb_entries, work_orders, and
--    inspections for high-throughput dossier aggregation.
-- 4. Spatial index maintenance reminder for PostGIS project location queries.
--
-- NON-DESTRUCTIVE: This migration strictly ADDS indexes using IF NOT EXISTS.
-- It does NOT modify or drop any table, column, constraint, or V1 object.
-- ==============================================================================

-- 1. Project Jurisdiction & Status Composite Indexes
CREATE INDEX IF NOT EXISTS idx_projects_state_district_status
    ON projects (state, district, status);

CREATE INDEX IF NOT EXISTS idx_projects_district_category
    ON projects (district, work_category);

CREATE INDEX IF NOT EXISTS idx_projects_sanction_date
    ON projects (sanction_date DESC);

-- 2. Assessment Deterministic Ordering & History Lookup Optimization
CREATE INDEX IF NOT EXISTS idx_risk_assessments_proj_timestamp_id
    ON project_risk_assessments (project_id, assessment_timestamp DESC, id DESC);

CREATE INDEX IF NOT EXISTS idx_engine_results_assessment_engine
    ON engine_assessment_results (risk_assessment_id, engine_name);

-- 3. High-Concurrency Dossier Aggregation Join Indexes
CREATE INDEX IF NOT EXISTS idx_milestone_bills_project_status
    ON milestone_bills (project_id, status);

CREATE INDEX IF NOT EXISTS idx_bill_items_bill_id
    ON bill_items (bill_id);

CREATE INDEX IF NOT EXISTS idx_bill_mb_mapping_bill_item
    ON bill_mb_item_mappings (bill_item_id);

CREATE INDEX IF NOT EXISTS idx_mb_entries_mb_id_folio_page
    ON mb_entries (mb_id, folio_page_number);

CREATE INDEX IF NOT EXISTS idx_field_inspections_project_date
    ON field_inspection_reports (project_id, inspection_date DESC);

CREATE INDEX IF NOT EXISTS idx_project_photos_project_captured
    ON project_photos (project_id, exif_capture_timestamp DESC);

CREATE INDEX IF NOT EXISTS idx_work_orders_contractor_id
    ON work_orders (contractor_id);

CREATE INDEX IF NOT EXISTS idx_contractor_obs_contractor_date
    ON contractor_performance_observations (contractor_id, recorded_date DESC);
