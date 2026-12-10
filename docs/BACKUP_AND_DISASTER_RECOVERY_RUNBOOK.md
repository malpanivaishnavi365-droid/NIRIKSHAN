# NIRIKSHAN (निरीक्षण) — Backup & Disaster Recovery Runbook
## Recovery Readiness, Manifest Verification & Topological Ordering

### 1. Overview & Objectives
This runbook establishes procedures for disaster recovery readiness, database snapshot manifest verification, and dry-run restoration validation for NIRIKSHAN.

- **Target RPO (Recovery Point Objective)**: 15 minutes (via automated WAL archiving).
- **Target RTO (Recovery Time Objective)**: 60 minutes (via containerized schema bootstrap and topological restore).

---

### 2. Cryptographic Backup Manifest (`BackupManifestService.java`)
Every backup snapshot produces an immutable `BackupManifest` containing:
- Snapshot UUID and UTC creation timestamp.
- Flyway schema migration version (e.g. `V2.0`).
- Core table inventory across 15 domain tables.
- Cryptographic SHA-256 checksums per table and overall manifest digest.

---

### 3. Topological Restoration Sequence
Due to strict foreign key constraints in PostgreSQL, data restoration must execute in exact topological order:
```
Step 1: projects (Master Aggregate Root)
Step 2: sanction_orders, contractors
Step 3: work_orders
Step 4: measurement_books, milestone_bills
Step 5: mb_entries, bill_items
Step 6: bill_mb_mappings
Step 7: field_inspections, project_photos, evidence_records
Step 8: project_risk_assessments, engine_assessment_results
```

---

### 4. Operational Recovery Execution Steps
1. **Pre-flight Integrity Check**:
   Validate manifest SHA-256 digest against recorded baseline:
   ```bash
   # Dry-run validation via authenticated endpoint
   curl -X GET http://localhost:8080/api/v1/backup/dry-run-restore -H "Authorization: Bearer <ADMIN_TOKEN>"
   ```
2. **Schema Bootstrap**:
   Ensure PostgreSQL 16 + PostGIS 3.4 is running with clean database, then execute Flyway migrations:
   ```bash
   cd backend && .\mvnw.cmd flyway:migrate
   ```
3. **Data Ingestion**:
   Restore table snapshots following the 8-step topological sequence using `pg_restore` or COPY.
4. **Post-Restore Integrity Audit**:
   Verify record counts and spatial GiST index health before opening the API Gateway to incoming traffic.
