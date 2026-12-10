# NIRIKSHAN — REST API Reference (Single Source of Truth)
**Specification Version:** Release Candidate 1 (RC-1 Verified)  
**Base Path:** `/api/v1`  
**Authentication Scheme:** OpenID Connect (OIDC) JWT (`Authorization: Bearer <token>`)  
**Mandatory Tracking Header:** `X-Correlation-ID: <UUID>` (echoed back in response header)  
**Standard Response Formats:** JSON with ISO-8601 UTC timestamps

---

## 1. Inventory Summary

The NIRIKSHAN Spring Boot backend exposes **15 domain controller endpoint mappings** across **14 unique route path patterns** (with `/api/v1/projects/{projectId}/assessments` supporting both `POST` and `GET`), plus the unauthenticated `/health` endpoint.

```
+-----------------------------------+-------------------------------------------------------------+
| Resource Domain                   | Endpoint Count                                              |
+-----------------------------------+-------------------------------------------------------------+
| Project Assessments               | 3 endpoints (1 POST, 2 GET)                                 |
| Project Master, Dossier & Data    | 9 endpoints (9 GET)                                         |
| Contractor Profile                | 1 endpoint  (1 GET)                                         |
| Analytics & Portfolio Summary     | 2 endpoints (2 GET)                                         |
| Total Domain Endpoints            | 15 endpoints across 14 unique route path patterns           |
| System Health                     | 1 endpoint  (GET /health)                                   |
+-----------------------------------+-------------------------------------------------------------+
```

---

## 2. Security & Role-Based Access Control (RBAC)

All domain endpoints enforce `@PreAuthorize` guards using Spring Security SpEL expressions delegating to `ProjectSecurityService`.

### Role Hierarchy & Definitions
The backend strictly accepts the following five canonical roles:
- **`ROLE_NIRIKSHAN_ADMIN`**: Full nationwide administrative and audit access.
- **`ROLE_RISK_ANALYST`**: State-scoped risk analyst or nationwide risk auditor (if `nationwide_access=true`).
- **`ROLE_DISTRICT_REVIEWER`**: District-scoped verification officer restricted to assigned district and state.
- **`ROLE_FIELD_INSPECTOR`**: Field-level inspector. Denied from high-level portfolio analytics, contractor profiles, and assessment triggers.
- **`ROLE_GUEST`**: Unprivileged read-only role with no access to sensitive records.

*Note on Deprecated / Fictitious Role Names:* Role labels such as `SUPER_ADMIN`, `NATIONAL_AUDITOR`, `STATE_ANALYST`, and `DISTRICT_OFFICER` are documentation personas only. The actual security configuration and JWT role converter strictly require and evaluate `ROLE_NIRIKSHAN_ADMIN`, `ROLE_RISK_ANALYST`, and `ROLE_DISTRICT_REVIEWER`.

### Cross-Cutting Security Rules
1. **Jurisdiction Verification:**
   - Resource access for `ROLE_DISTRICT_REVIEWER` and `ROLE_RISK_ANALYST` is verified via `@projectSecurityService.canAssessProject(authentication, #projectId)` or `@projectSecurityService.canAccessProject(authentication, #projectId)`.
   - Access is fail-closed: mismatched district/state claims result in `403 Forbidden`.
2. **Contractor Data Isolation:**
   - In `ContractorController.getContractor`, access is dynamically scoped: a district reviewer or state analyst can only view a contractor's profile if that contractor has active work orders in their jurisdiction; otherwise, unauthorized project IDs and records are scrubbed.

---

## 3. Complete Endpoints Catalog

### Domain A: Project Risk Assessments (`ProjectAssessmentController`)

#### A1. Trigger Project Verification Risk Assessment
- **Route:** `POST /api/v1/projects/{projectId}/assessments`
- **Method Handler:** `ProjectAssessmentController.assessProject`
- **Roles Required:** `@PreAuthorize("hasAnyRole('NIRIKSHAN_ADMIN', 'RISK_ANALYST', 'DISTRICT_REVIEWER') and @projectSecurityService.canAssessProject(authentication, #projectId)")`
- **Request Body (Optional):** `AssessmentTriggerRequest` (fields: `triggerType`, `correlationId`)
- **Response Status:** `200 OK`
- **Response Body:** `ProjectAssessmentResponse`
  - Includes: `assessmentSummary` (scores, priority level, completeness index), `engineResults` (5 engines), `crossEvidenceTriangulation`, `explainabilityReport`.

#### A2. Retrieve Assessment History
- **Route:** `GET /api/v1/projects/{projectId}/assessments`
- **Method Handler:** `ProjectAssessmentController.getAssessmentHistory`
- **Roles Required:** `@PreAuthorize("hasAnyRole('NIRIKSHAN_ADMIN', 'RISK_ANALYST', 'DISTRICT_REVIEWER') and @projectSecurityService.canAssessProject(authentication, #projectId)")`
- **Response Status:** `200 OK`
- **Response Body:** `List<HistoricalAssessmentResponse>`
  - Strictly ordered newest first by `assessmentTimestamp DESC, id DESC`.

#### A3. Retrieve Latest Project Assessment
- **Route:** `GET /api/v1/projects/{projectId}/assessments/latest`
- **Method Handler:** `ProjectAssessmentController.getLatestAssessment`
- **Roles Required:** `@PreAuthorize("hasAnyRole('NIRIKSHAN_ADMIN', 'RISK_ANALYST', 'DISTRICT_REVIEWER') and @projectSecurityService.canAssessProject(authentication, #projectId)")`
- **Response Status:** `200 OK` (or `404 Not Found` if unassessed)
- **Response Body:** `HistoricalAssessmentResponse`

---

### Domain B: Project Master Data, Dossier & Financials (`ProjectDossierController`)

#### B1. List Projects with Scoped Pagination
- **Route:** `GET /api/v1/projects`
- **Method Handler:** `ProjectDossierController.listProjects`
- **Roles Required:** `@PreAuthorize("hasAnyRole('NIRIKSHAN_ADMIN', 'RISK_ANALYST', 'DISTRICT_REVIEWER')")`
- **Query Parameters:** `page` (default 0), `size` (default 20, max 100), `search`, `district`, `state`, `status`, `workCategory`, `priorityLevel`.
- **Response Status:** `200 OK`
- **Response Body:** `ProjectPageResponse<ProjectSummaryDto>`

#### B2. Get Project Master Details
- **Route:** `GET /api/v1/projects/{projectId}`
- **Method Handler:** `ProjectDossierController.getProjectMaster`
- **Roles Required:** `@PreAuthorize("hasAnyRole('NIRIKSHAN_ADMIN', 'RISK_ANALYST', 'DISTRICT_REVIEWER') and @projectSecurityService.canAccessProject(authentication, #projectId)")`
- **Response Status:** `200 OK`
- **Response Body:** `ProjectMasterDto`

#### B3. Get Complete Project Evidence Dossier Aggregate
- **Route:** `GET /api/v1/projects/{projectId}/dossier`
- **Method Handler:** `ProjectDossierController.getProjectDossier`
- **Roles Required:** `@PreAuthorize("hasAnyRole(...) and @projectSecurityService.canAccessProject(...)")`
- **Response Status:** `200 OK`
- **Response Body:** `ProjectDossierDto`
  - Aggregates project master, sanction orders, milestone bills, measurement books, work orders, field inspections, photo evidence, and latest AI assessment.

#### B4. Get Project Financials & Allocation Breakdown
- **Route:** `GET /api/v1/projects/{projectId}/financials`
- **Method Handler:** `ProjectDossierController.getProjectFinancials`
- **Roles Required:** `@PreAuthorize("hasAnyRole(...) and @projectSecurityService.canAccessProject(...)")`
- **Response Status:** `200 OK`
- **Response Body:** `ProjectFinancialsDto`

#### B5. Get Measurement Books & Measurement Folios
- **Route:** `GET /api/v1/projects/{projectId}/measurement-books`
- **Method Handler:** `ProjectDossierController.getProjectMeasurementBooks`
- **Roles Required:** `@PreAuthorize("hasAnyRole(...) and @projectSecurityService.canAccessProject(...)")`
- **Response Status:** `200 OK`
- **Response Body:** `List<MeasurementBookDto>`

#### B6. Get Milestone Bills & Bill-to-MB Item Mappings
- **Route:** `GET /api/v1/projects/{projectId}/bills`
- **Method Handler:** `ProjectDossierController.getProjectBills`
- **Roles Required:** `@PreAuthorize("hasAnyRole(...) and @projectSecurityService.canAccessProject(...)")`
- **Response Status:** `200 OK`
- **Response Body:** `List<MilestoneBillDto>`

#### B7. Get Work Orders & Contractor Profile Links
- **Route:** `GET /api/v1/projects/{projectId}/work-orders`
- **Method Handler:** `ProjectDossierController.getProjectWorkOrders`
- **Roles Required:** `@PreAuthorize("hasAnyRole(...) and @projectSecurityService.canAccessProject(...)")`
- **Response Status:** `200 OK`
- **Response Body:** `List<WorkOrderDto>`

#### B8. Get Field Inspection Reports
- **Route:** `GET /api/v1/projects/{projectId}/inspections`
- **Method Handler:** `ProjectDossierController.getProjectInspections`
- **Roles Required:** `@PreAuthorize("hasAnyRole(...) and @projectSecurityService.canAccessProject(...)")`
- **Response Status:** `200 OK`
- **Response Body:** `List<FieldInspectionDto>`

#### B9. Get Photographic Evidence with EXIF Metadata
- **Route:** `GET /api/v1/projects/{projectId}/evidence`
- **Method Handler:** `ProjectDossierController.getProjectEvidence`
- **Roles Required:** `@PreAuthorize("hasAnyRole(...) and @projectSecurityService.canAccessProject(...)")`
- **Response Status:** `200 OK`
- **Response Body:** `ProjectEvidenceDto`

---

### Domain C: Contractor Registry & Profile (`ContractorController`)

#### C1. Get Contractor Profile & Past Performance
- **Route:** `GET /api/v1/contractors/{contractorId}`
- **Method Handler:** `ContractorController.getContractor`
- **Roles Required:** `@PreAuthorize("hasAnyRole('NIRIKSHAN_ADMIN', 'RISK_ANALYST', 'DISTRICT_REVIEWER')")`
- **Geographic Scoping:** Automatically scoped by caller's jurisdiction.
- **Response Status:** `200 OK`
- **Response Body:** `ContractorDetailDto`

---

### Domain D: Executive Analytics (`AnalyticsController`)

#### D1. Get High-Level Portfolio Analytics Summary
- **Route:** `GET /api/v1/analytics/summary`
- **Method Handler:** `AnalyticsController.getSummary`
- **Roles Required:** `@PreAuthorize("hasAnyRole('NIRIKSHAN_ADMIN', 'RISK_ANALYST', 'DISTRICT_REVIEWER')")`
- **Response Status:** `200 OK`
- **Response Body:** `AnalyticsSummaryDto`
  - Portfolio outlay, average physical progress, risk distribution histogram, completeness distribution, work category counts, and district comparison summary.

#### D2. Get District-Level Risk Breakdown Comparison
- **Route:** `GET /api/v1/analytics/districts`
- **Method Handler:** `AnalyticsController.getDistricts`
- **Roles Required:** `@PreAuthorize("hasAnyRole('NIRIKSHAN_ADMIN', 'RISK_ANALYST', 'DISTRICT_REVIEWER')")`
- **Response Status:** `200 OK`
- **Response Body:** `List<DistrictAnalyticsDto>`

---

### Domain E: System Health (`HealthController`)

#### E1. Service Health Check
- **Route:** `GET /health` (or `/api/v1/health`)
- **Method Handler:** `HealthController.checkHealth`
- **Security:** Public (`permitAll()`)
- **Response Status:** `200 OK`
- **Response Body:** `{"status":"UP","service":"nirikshan-backend","timestamp":"...","modelVersion":"0.1.0-scaffold"}`

---

## 4. Python AI Service Microservice Contract

The Java backend calls the Python FastAPI service synchronously:
- **Base URL:** `${AI_SERVICE_BASE_URL:http://localhost:8000}`
- **Path:** `/api/v1/ai/assess-project`
- **Method:** `POST`
- **Request Header:** `X-Correlation-ID: <UUID>`
- **Request Body:** JSON serialized `ProjectAssessmentRequest`
- **Response Body:** JSON serialized `ProjectAssessmentResponse`
