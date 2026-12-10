# PHASE 0 — NIRIKSHAN REPOSITORY AUDIT

**Date:** 2026-12-09  
**Repository:** `C:\Users\malpa\Projects\NIRIKSHAN` (`main` @ `6c48a65f` + working tree enhancements)  
**Audit Standard:** Read-Only Evidence-Based Inspection

---

## 1. Frontend Architecture & Portals (`frontend/src/`)

| Portal / Page | File Path | Status |
|---|---|---|
| **Public Citizen Portal (Default `/` Entry)** | `frontend/src/pages/dashboards/GuestDashboard.tsx`, `PublicProjectListPage.tsx`, `PublicProjectDetailPage.tsx`, `ProjectMapPage.tsx`, `QrCodeSvg.tsx` | **EXISTING AND VERIFIED** (build + browser verified) |
| **Jan Aavashyakta (Citizen Dev Requests)** | `frontend/src/pages/JanAavashyaktaPage.tsx`, `frontend/src/api/citizen.ts` | **IMPLEMENTED AND TESTED** (unit + browser verified; needs AI conversational intake, duplicate check & dispute/timeline enhancements) |
| **Citizen Ground Observations** | `frontend/src/pages/CitizenObservationsPage.tsx` | **IMPLEMENTED AND TESTED** (separate from Jan Aavashyakta; needs AI intake & dispute integration) |
| **Government Login & Dev Simulator** | `frontend/src/pages/GovernmentLoginPage.tsx`, `frontend/src/components/RoleSwitcher.tsx`, `frontend/src/api/client.ts` | **IMPLEMENTED AND TESTED** (clean Public vs. Gov separation; simulator gated to `DEV` / `VITE_ENABLE_ROLE_SIMULATOR=true`) |
| **Ministry Admin Portal** | `frontend/src/pages/dashboards/AdminDashboard.tsx`, `AnalyticsPage.tsx` | **PARTIALLY IMPLEMENTED** (fallback stats when backend offline; needs consolidated AI Review Queue & Observability link) |
| **State Risk Analyst Portal** | `frontend/src/pages/dashboards/AnalystDashboard.tsx` | **PARTIALLY IMPLEMENTED** |
| **District Reviewer Portal** | `frontend/src/pages/dashboards/ReviewerDashboard.tsx`, `ProjectListPage.tsx`, `ProjectDetailPage.tsx`, `ReviewerCitizenQueuePage.tsx` | **PARTIALLY IMPLEMENTED** (needs AI Review Queue, Policy/Confidence Gates, SLA alerts, & Dispute handling) |
| **Field Inspector Portal** | `frontend/src/pages/dashboards/InspectorDashboard.tsx`, `frontend/src/utils/offlineStorage.ts` | **PARTIALLY IMPLEMENTED** (static demo assignments; `offlineStorage.ts` unused; needs AI Inspection Assistant, Claimed-vs-Observed, Evidence Intelligence, & Safe Offline Sync) |

---

## 2. Backend Architecture (`backend/src/main/java/com/nirikshan/`)

- **Core Controllers:** `ProjectDossierController`, `ProjectAssessmentController`, `AnalyticsController`, `ContractorController`, `FieldInspectionController`, `HealthController`, `ReportingController`, `RetentionController`, `SearchController`, `AuditController`, `BackupController`, `NotificationController`, `AuthController`.
- **Citizen Portal Controllers (`com.nirikshan.citizen.controller`):** `PublicProjectController` (`/public/projects`), `JanAavashyaktaController` (`/public/requests`), `CitizenObservationController` (`/public/observations`), `CitizenReviewController` (`/reviewer/citizen`).
- **Security (`com.nirikshan.config`, `com.nirikshan.security`):** `SecurityConfig` (stateless OAuth2 JWT + `/public/**` permitAll), `JwtRoleConverter`, `LocalDemoJwtDecoderConfig` (`@Profile("local-demo")`), `ProjectSecurityService` (fail-closed geographic scope).
- **Notifications & Audit:** `NotificationService` (in-memory `ConcurrentLinkedDeque`, idempotency keys, role/district routing), `AuditService` (in-memory hash-chained `ConcurrentLinkedDeque`).
- **Evidence:** `FileValidationService` (25MB, PDF/JPEG/PNG magic bytes, SHA-256), `LocalStorageService` (path-traversal safe).
- **AI Client:** `AiServiceClient` + `AiServiceCircuitBreaker` calling `POST /api/v1/ai/assess-project`.

---

## 3. AI Service (`ai-service/app/`)

- **FastAPI Router (`ai-service/app/api/router.py`):** `GET /api/v1/health`, `POST /api/v1/ai/assess-project`.
- **Existing 5 Verification Engines (`ai-service/app/engines/`):**
  1. `duplicate_detection.py` (`w=0.25`)
  2. `cost_anomaly.py` (`w=0.20`)
  3. `progress_expenditure.py` (`w=0.20`)
  4. `visual_evidence.py` (`w=0.20`) — EXIF/GPS/timestamp/pHash + stage check
  5. `delay_prediction.py` (`w=0.15`)
- **Orchestrator (`orchestrator.py`):** Computes VPS (0–100) and DCI (`0.60` threshold). **138/138 unit tests pass.**
- **Missing Agentic AI Layer:** No Intake Agent, Classification Agent, RAG Case Memory Agent, Citizen Duplicate Agent, Policy/Confidence Gate Agent, Verification Intelligence Agent, SLA Predictive Agent, Action Agent, Audit Agent, or Langfuse/sanitized observability trace yet.

---

## 4. Database Schema (`backend/src/main/resources/db/migration/`)

- **`V1__initial_schema.sql`:** 30 core tables (`projects`, `sanction_orders`, `work_orders`, `measurement_books`, `mb_entries`, `milestone_bills`, `payment_vouchers`, `evidence_records`, `project_photos`, `field_inspection_reports`, `project_risk_assessments`, `engine_assessment_results`, `audit_events`, etc.).
- **`V2__performance_and_scalability_indexes.sql`:** Additive indexes (fixed against V1).
- **`V3__citizen_portal_enhancements.sql`:** 10 tables (`citizen_development_requests`, `request_attachments`, `request_supports`, `request_status_history`, `request_reviews`, `request_verifications`, `citizen_observations`, `observation_attachments`, `project_public_verifications`, `asset_handover_information`).
- **Missing Persistence for Agentic AI:** Tables for `agent_execution_logs`, `ai_decision_records`, `policy_evaluation_records`, `grievance_incident_groups`, `grievance_group_members`, `sla_prediction_records`, `citizen_dispute_records` (`V4__agentic_ai_intelligence.sql` needed — non-destructive).

---

## 5. Features to Reuse (Do Not Rebuild)
- Existing 5 AI verification engines + VPS/DCI orchestrator (`ai-service/app/engines/*`)
- `SecurityConfig`, `JwtRoleConverter`, `ProjectSecurityService`, `AuthController`
- `FileValidationService`, `LocalStorageService`, `AuditService`, `NotificationService`
- `PublicProjectController`, `JanAavashyaktaController`, `CitizenObservationController`, `CitizenReviewController`
- `GuestDashboard`, `PublicProjectListPage`, `PublicProjectDetailPage`, `ProjectMapPage`, `JanAavashyaktaPage`, `CitizenObservationsPage`, `InspectorDashboard`, `offlineStorage.ts`, `ReviewerCitizenQueuePage`
