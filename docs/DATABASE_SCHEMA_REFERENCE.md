# NIRIKSHAN — Database Schema Reference & Entity Mapping
**Specification Version:** Release Candidate 1 (RC-1)  
**Flyway Migration File:** `backend/src/main/resources/db/migration/V1__initial_schema.sql` (418 lines)  
**Target RDBMS:** PostgreSQL 16+ with PostGIS 3.4+ extension  
**Spatial Reference System (SRID):** EPSG:4326 (WGS 84 coordinate system)

---

## 1. Table Count Reconciliation (21 vs 30 Tables)

Prior architectural audits referenced both **"21 tables"** and **"30 tables"**. This document reconciles both counts definitively:

- **21 Operational & Domain Tables:** The original core entity model of the NIRIKSHAN MPLADS ingestion, administrative jurisdiction, physical project tracking, contracts, measurement books (MB), milestone billing, and payment disbursements (tables 1–21).
- **9 Risk Assessment, Evidence Triangulation & Audit Tables:** The analytical layer consisting of geotagged project photos, field inspection reports, composite risk assessments, engine execution results, three finding triangulation reference tables, and the immutable audit trail (tables 22–30).
- **Definitive Total in `V1__initial_schema.sql`:** Exactly **30 `CREATE TABLE` statements**.

```
+---------------------------------------------------------------------------------+
|                       NIRIKSHAN DATABASE SCHEMA (30 TABLES)                     |
+-------------------------------------------------------+-------------------------+
|                Core Domain Layer                      |    Analytical Layer     |
|                   (21 Tables)                         |       (9 Tables)        |
+-------------------------------------------------------+-------------------------+
| 1.  source_import_batches                             | 22. project_photos      |
| 2.  imported_source_records                           | 23. field_inspection_   |
| 3.  constituencies                                    |     reports             |
| 4.  members_of_parliament                             | 24. project_risk_       |
| 5.  district_authorities                              |     assessments         |
| 6.  implementing_agencies                             | 25. risk_assessment_    |
| 7.  projects                                          |     inspection_mappings |
| 8.  recommendations                                   | 26. engine_assessment_  |
| 9.  sanction_orders                                   |     results             |
| 10. contractor_records                                | 27. finding_evidence_   |
| 11. work_orders                                       |     references          |
| 12. contractor_performance_observations               | 28. finding_project_    |
| 13. evidence_records                                  |     references          |
| 14. measurement_books                                 | 29. finding_record_     |
| 15. mb_entries                                        |     references          |
| 16. mb_rough_notebooks                                | 30. audit_events        |
| 17. rough_notes                                       |                         |
| 18. milestone_bills                                   |                         |
| 19. bill_items                                        |                         |
| 20. bill_mb_item_mappings                             |                         |
| 21. payment_vouchers                                  |                         |
+-------------------------------------------------------+-------------------------+
```

---

## 2. Table Catalog, Primary Keys & JPA Entity Mappings

| # | Table Name | Primary Key | Key Foreign Keys / Spatial Columns | Matching Java Entity |
|---|------------|-------------|------------------------------------|----------------------|
| 1 | `source_import_batches` | `id` (UUID) | None | `SourceImportBatch.java` |
| 2 | `imported_source_records` | `id` (UUID) | `batch_id` -> `source_import_batches(id)` | `ImportedSourceRecord.java` |
| 3 | `constituencies` | `id` (UUID) | `boundary_geom` (GEOMETRY MultiPolygon/Polygon SRID 4326) | `Constituency.java` |
| 4 | `members_of_parliament` | `id` (UUID) | `constituency_id` -> `constituencies(id)` | `MemberOfParliament.java` |
| 5 | `district_authorities` | `id` (UUID) | `boundary_geom` (GEOMETRY SRID 4326) | `DistrictAuthority.java` |
| 6 | `implementing_agencies` | `id` (UUID) | None | `ImplementingAgency.java` |
| 7 | `projects` | `id` (UUID) | `constituency_id`, `district_authority_id`, `implementing_agency_id`, `location_geom` (GEOMETRY Point SRID 4326) | `Project.java` |
| 8 | `recommendations` | `id` (UUID) | `project_id`, `mp_id` | `Recommendation.java` |
| 9 | `sanction_orders` | `id` (UUID) | `project_id`, `district_authority_id` | `SanctionOrder.java` |
| 10 | `contractor_records` | `id` (UUID) | Unique `pan_number` | `ContractorRecord.java` |
| 11 | `work_orders` | `id` (UUID) | `project_id`, `contractor_id` | `WorkOrder.java` |
| 12 | `contractor_performance_observations` | `id` (UUID) | `contractor_id`, `work_order_id` | `ContractorPerformanceObservation.java` |
| 13 | `evidence_records` | `id` (UUID) | `project_id` | `EvidenceRecord.java` |
| 14 | `measurement_books` | `id` (UUID) | `project_id` | `MeasurementBook.java` |
| 15 | `mb_entries` | `id` (UUID) | `mb_id` -> `measurement_books(id)` | `MbEntry.java` |
| 16 | `mb_rough_notebooks` | `id` (UUID) | `mb_id` -> `measurement_books(id)` | `MbRoughNotebook.java` |
| 17 | `rough_notes` | `id` (UUID) | `notebook_id` -> `mb_rough_notebooks(id)` | `RoughNote.java` |
| 18 | `milestone_bills` | `id` (UUID) | `project_id`, `work_order_id` | `MilestoneBill.java` |
| 19 | `bill_items` | `id` (UUID) | `bill_id` -> `milestone_bills(id)` | `BillItem.java` |
| 20 | `bill_mb_item_mappings` | `id` (UUID) | `bill_item_id`, `mb_entry_id` | `BillMbItemMapping.java` |
| 21 | `payment_vouchers` | `id` (UUID) | `bill_id` -> `milestone_bills(id)` | `PaymentVoucher.java` |
| 22 | `project_photos` | `id` (UUID) | `project_id`, `location_geom` (GEOMETRY Point SRID 4326) | `ProjectPhoto.java` |
| 23 | `field_inspection_reports` | `id` (UUID) | `project_id`, `inspection_geom` (GEOMETRY Point SRID 4326) | `FieldInspectionReport.java` |
| 24 | `project_risk_assessments` | `id` (UUID) | `project_id` -> `projects(id)` | `ProjectRiskAssessment.java` |
| 25 | `risk_assessment_inspection_mappings` | `id` (UUID) | `assessment_id`, `inspection_report_id` | `RiskAssessmentInspectionMapping.java` |
| 26 | `engine_assessment_results` | `id` (UUID) | `assessment_id` -> `project_risk_assessments(id)` | `EngineAssessmentResult.java` |
| 27 | `finding_evidence_references` | `id` (UUID) | `engine_result_id`, `evidence_record_id` | `FindingEvidenceReference.java` |
| 28 | `finding_project_references` | `id` (UUID) | `engine_result_id`, `referenced_project_id` | `FindingProjectReference.java` |
| 29 | `finding_record_references` | `id` (UUID) | `engine_result_id` | `FindingRecordReference.java` |
| 30 | `audit_events` | `id` (UUID) | Immutable audit log, indexed by `entity_name`, `entity_id`, `created_at` | `AuditEvent.java` |

---

## 3. Spatial Columns and PostGIS Requirements

The following four tables feature spatial geometry columns:

1. **`constituencies.boundary_geom`**: MultiPolygon/Polygon (EPSG:4326). Represents the official geographical boundary of the parliamentary constituency.
2. **`district_authorities.boundary_geom`**: MultiPolygon/Polygon (EPSG:4326). Represents the district administrative jurisdiction.
3. **`projects.location_geom`**: Point (EPSG:4326). Represents the planned or sanctioned physical coordinates of the project.
4. **`project_photos.location_geom`**: Point (EPSG:4326). Represents the captured EXIF GPS coordinates of on-site project photography.
5. **`field_inspection_reports.inspection_geom`**: Point (EPSG:4326). Represents the inspector's physical coordinates during on-site verification.

### Spatial Indexing
Each spatial column is indexed using Generalized Search Trees (`GiST`):
```sql
CREATE INDEX idx_constituencies_geom ON constituencies USING GIST (boundary_geom);
CREATE INDEX idx_district_authorities_geom ON district_authorities USING GIST (boundary_geom);
CREATE INDEX idx_projects_location_geom ON projects USING GIST (location_geom);
CREATE INDEX idx_project_photos_geom ON project_photos USING GIST (location_geom);
CREATE INDEX idx_field_inspection_reports_geom ON field_inspection_reports USING GIST (inspection_geom);
```

---

## 4. Deterministic Ordering and Indexing for Assessment Queries

To support deterministic pagination and high-throughput retrieval:
- `project_risk_assessments` contains a composite B-Tree index:
  ```sql
  CREATE INDEX idx_project_risk_assessments_project_timestamp_id 
    ON project_risk_assessments (project_id, assessment_timestamp DESC, id DESC);
  ```
- This satisfies the deterministic repository queries:
  `findByProjectIdOrderByAssessmentTimestampDescIdDesc(UUID projectId, Pageable pageable)`
  and
  `findFirstByProjectIdOrderByAssessmentTimestampDescIdDesc(UUID projectId)`.
