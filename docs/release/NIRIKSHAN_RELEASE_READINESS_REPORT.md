# NIRIKSHAN — RELEASE READINESS REPORT

**Document ID:** `NIR-REL-001`  
**Assessment Date:** 2026-12-09  
**Current Status:** **IMPLEMENTATION PARTIALLY COMPLETE**

---

## 1. Release Readiness Summary

NIRIKSHAN has a solid core foundation (30-table V1 PostgreSQL/PostGIS schema, fail-closed Spring Security JWT/RBAC architecture, 5 deterministic explainable AI engines with 138 passing tests, and an institutional React/Leaflet frontend that builds cleanly). However, **it is NOT yet ready for production release** due to the following verified blockers.

---

## 2. Blocking Issues Before Production Release

1. **Broken Flyway `V2__performance_and_scalability_indexes.sql`:** References 5 non-existent tables/columns (`assessment_id`, `bill_mb_mappings`, `mb_entries.item_sequence`, `field_inspections`, `project_photos.captured_at`). Clean DB startup will fail until corrected (requires DB migration approval).
2. **Double `/api/v1` URL Prefix on 4 Core Controllers:** `application.yml` sets `server.servlet.context-path: /api/v1`, while `ProjectDossierController`, `ProjectAssessmentController`, `AnalyticsController`, and `ContractorController` also declare `@RequestMapping("/api/v1/...")`, resulting in `/api/v1/api/v1/...` at runtime.
3. **In-Memory / Non-Persisted Operational Workflows:**
   - `FieldInspectionService` does not persist to `field_inspection_reports`; `InspectorDashboard.tsx` uses static Varanasi mock data and `offlineStorage.ts` is unused.
   - `AuditService` stores events in memory instead of `audit_events`.
   - `DataRetentionService` and `NotificationService` are in-memory; `BackupController` uses hardcoded counts.
   - No evidence file upload controller exists for `FileValidationService` / `LocalStorageService`.
4. **No Public Citizen Backend Endpoint:** `SecurityConfig.java` requires authentication on `/api/v1/projects`, so `GUEST` falls back to static `CANONICAL_PUBLIC_PROJECTS` in the frontend.
5. **Unverified Live Integration & Zero Frontend Tests:** PostgreSQL/PostGIS integration tests (`NirikshanSchemaValidationTest`, `DatabaseSeederIntegrationTest`, `ProjectSeederRollbackTest`), end-to-end Backend↔AI↔DB integration, and frontend automated tests have not been executed.

---

## 3. Fixes Applied in This Cycle

1. Fixed `ProjectMapPage.tsx` `getPriorityAlertConfig` so `CRITICAL`, `MODERATE`, and `NOT_EVALUATED` render distinct institutional colors instead of defaulting to green `LOW`.
2. Fixed `ProjectMapPage.tsx` RBAC leak so `FIELD_INSPECTOR` cannot view AI alert halos, VPS scores, or internal dossier links on the map, and switched to `useActiveUser()` for live role-switch updates.
3. Fixed `ProjectListPage.tsx` `nirikshan_user_changed` event listener cleanup leak.
4. Fixed `ProjectDetailPage.tsx` Tab 6 (`evidence`) to handle `vault://` URLs safely, show honest `GPS metadata unavailable` when EXIF GPS is absent, and render `evidence.records` documents.
5. Mapped `CircuitBreakerOpenException` to HTTP 503 in `GlobalExceptionHandler.java`.
6. Added `PATCH` to `SecurityConfig.java` CORS `allowedMethods`.
7. Added fail-closed `scope.isAuthorized()` check in `AuditController.java`.
