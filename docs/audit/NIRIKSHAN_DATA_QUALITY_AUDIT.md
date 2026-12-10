# NIRIKSHAN — DATA QUALITY, SCHEMAS & INTEGRITY AUDIT

**Document ID:** `NIR-DAT-001`  
**Audit Date:** 2026-12-09  
**Scope:** Flyway Migrations (`V1`, `V2`), JPA Entities, Synthetic Fixtures & Spatial/Financial Precision

---

## 1. Database Schema & Flyway Migration Audit

### `V1__initial_schema.sql`
Enables `postgis` and `uuid-ossp`, and creates **30 tables**:
- Provenance & Source: `source_import_batches`, `imported_source_records`
- Master & Jurisdiction: `constituencies` (`MultiPolygon, 4326` + GIST), `members_of_parliament`, `district_authorities`, `implementing_agencies`, `projects` (`Point, 4326` + GIST, unique `work_code`), `recommendations`, `sanction_orders`
- Execution & Contractors: `contractor_records`, `work_orders`, `contractor_performance_observations`
- Evidence & Financials: `evidence_records`, `measurement_books`, `mb_entries`, `mb_rough_notebooks`, `rough_notes`, `milestone_bills`, `bill_items`, `bill_mb_item_mappings`, `payment_vouchers`, `project_photos` (indexed `perceptual_hash`)
- Inspections, AI & Audit: `field_inspection_reports`, `project_risk_assessments`, `risk_assessment_inspection_mappings`, `engine_assessment_results`, `finding_evidence_references`, `finding_project_references`, `finding_record_references`, `audit_events`

### CRITICAL DEFECT: `V2__performance_and_scalability_indexes.sql`
`V2` contains **5 invalid SQL statements** that reference tables/columns that do not exist in `V1__initial_schema.sql`:
1. `ON engine_assessment_results (assessment_id, engine_name)` — `V1` column is `risk_assessment_id`.
2. `ON bill_mb_mappings (bill_item_id)` — `V1` table is `bill_mb_item_mappings`.
3. `ON mb_entries (mb_id, item_sequence)` — `V1` `mb_entries` has no `item_sequence` column.
4. `ON field_inspections (project_id, inspection_date DESC)` — `V1` table is `field_inspection_reports`.
5. `ON project_photos (project_id, captured_at DESC)` — `V1` `project_photos` has `exif_capture_timestamp` / `created_at`, not `captured_at`.

**Impact:** Clean Flyway migration against PostgreSQL 16 + PostGIS will fail on `V2`. Requires explicit approval before modifying/applying DB migrations.

---

## 2. Unused Relational Tables vs. In-Memory Services

- **Unused V1 Tables:** `risk_assessment_inspection_mappings`, `finding_evidence_references`, `finding_project_references`, `finding_record_references` have no JPA entities/repositories (`AssessmentPersistenceService` stores references in `engine_assessment_results.engine_metadata` JSONB instead).
- **In-Memory Services Not Persisting to V1 Tables:** `AuditService` (in-memory `ConcurrentLinkedDeque`, does not write `audit_events`) and `FieldInspectionService` (in-memory deduplication map, does not write `field_inspection_reports`).

---

## 3. Canonical Public Fixture & Spatial Integrity

- `frontend/src/data/publicProjects.ts` (`CANONICAL_PUBLIC_PROJECTS`) defines 5 Varanasi projects (`EDUCATION`: 1, `DRINKING_WATER`: 1, `ROADS`: 1, `COMMUNITY_INFRASTRUCTURE` / `COMMUNITY_BUILDINGS` -> `Other`: 2, `HEALTH`: 0).
- Missing coordinates are never fabricated; `ProjectMapPage.tsx` and `PublicProjectDetailPage.tsx` preserve project identity and inform the user when coordinates are unavailable.
- Monetary fields in Java entities use `BigDecimal` / `NUMERIC(14, 2)` in SQL.
