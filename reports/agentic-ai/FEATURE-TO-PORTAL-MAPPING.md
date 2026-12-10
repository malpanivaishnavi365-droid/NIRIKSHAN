# FEATURE-TO-PORTAL MAPPING & IMPLEMENTATION PLAN

| Capability | Target Portal / Layer | Existing Files to Reuse | New / Modified Files |
|---|---|---|---|
| **Shared 9-Agent Intelligence Layer** (Intake, Classification, RAG Case Memory, Duplicate, Policy, Verification, SLA Predictive, Action, Audit) | `ai-service/` | `ai-service/app/api/router.py`, `visual_evidence.py`, `duplicate_detection.py` | `ai-service/app/agents/*.py`, `ai-service/app/schemas/agentic.py`, `ai-service/app/observability/tracer.py`, `ai-service/tests/test_agentic_layer.py` |
| **Agentic Persistence & Migrations** | `backend/` DB | `V1`–`V3`, `AuditService`, `NotificationService` | `V4__agentic_ai_intelligence.sql`, `backend/src/main/java/com/nirikshan/agentic/*` (Entities, Repos, Services, Controller) |
| **A1–A4: Multilingual Voice/Text AI Intake, Confirmation Gate, Duplicate Check, Disputes** | Public Citizen Portal | `JanAavashyaktaPage.tsx`, `CitizenObservationsPage.tsx`, `citizen.ts` | `frontend/src/components/CitizenAiIntakeModal.tsx`, updates to `JanAavashyaktaPage.tsx` & `CitizenObservationsPage.tsx` |
| **B1–B5: AI Inspection Assistant, Claimed-vs-Observed, Evidence Intelligence, Offline Sync** | Field Inspector Portal | `InspectorDashboard.tsx`, `offlineStorage.ts`, `FieldInspectionController.java` | Enhanced `offlineStorage.ts`, `InspectorDashboard.tsx`, `FieldInspectionService.java` |
| **C1–C4: Consolidated AI Review Queue, Policy & Confidence Gates, Human Decisions** | Admin / District Reviewer Portal | `ReviewerCitizenQueuePage.tsx`, `CitizenReviewController.java`, `ProjectSecurityService.java` | Enhanced `ReviewerCitizenQueuePage.tsx`, `AgenticGovernanceController.java` |
| **Observability (Sanitized Read-Only Trace View)** | Shared / Observability | `CorrelationIdFilter.java`, `AuditService.java` | `ObservabilityPage.tsx` (sanitized traces only; zero PII/tokens/internal VPS) |
