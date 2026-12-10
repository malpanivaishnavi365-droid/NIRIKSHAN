# NIRIKSHAN (निरीक्षण) — Role-Based Dashboards & Experience Guide
## Multi-Tiered Decision-Support UI & RBAC Architecture

### 1. Executive Summary
NIRIKSHAN implements five genuinely distinct dashboard experiences tailored to specific stakeholder tiers in the Members of Parliament Local Area Development Scheme (MPLADS) governance lifecycle.

Each role has an independent dashboard component, role-guarded navigation tabs, and fail-closed resource isolation enforced by both the Spring Boot API Gateway (`ProjectSecurityService`) and the React frontend router (`App.tsx` and `useActiveUser.ts`).

---

### 2. Role Overview & Experience Matrix

| Role Identifier | Primary Audience | Scope & Jurisdiction | Dashboard View | Permitted Navigation Tabs | Restricted Information |
|---|---|---|---|---|---|
| `GUEST` | Public citizens, researchers, media | Nationwide (Public aggregate) | `GuestDashboard` | Dashboard, GIS Map | Internal VPS scores, engine breakdowns, inspection remarks, contractor records, draft bills |
| `NIRIKSHAN_ADMIN` | Ministry officials, national auditors | Nationwide (requires explicit property opt-in) | `AdminDashboard` | Dashboard, Projects & Dossiers, GIS Map, Analytics | Protected by fail-closed flag `nirikshan.security.authorization.admin-nationwide-access-enabled` |
| `RISK_ANALYST` | State intelligence analysts | State-wide (or explicitly claimed nationwide) | `AnalystDashboard` | Dashboard, Projects & Dossiers, GIS Map, Analytics | Projects outside assigned State; cannot view or edit without jurisdiction match |
| `DISTRICT_REVIEWER` | District Collectors, Nodal Officers | District + State locked | `ReviewerDashboard` | Dashboard, Projects & Dossiers, GIS Map | Locked to specific district (e.g., Varanasi); other districts return HTTP 403 Forbidden |
| `FIELD_INSPECTOR` | Junior engineers, field officers | Assigned field site / district | `InspectorDashboard` | Dashboard, GIS Map | Hidden from portfolio analytics, dossier risk scores, contractor performance records |

---

### 3. Detailed Dashboard Specifications

#### 3.1 Public Citizen (`GUEST`)
- **Component:** `frontend/src/pages/dashboards/GuestDashboard.tsx`
- **Design Objective:** Public transparency without compromising sensitive audit leads or private inspection notes.
- **Key Features:**
  - Public project catalog metrics (total works, sanctioned amount, cumulative expenditure, average physical completion).
  - Sanitized district summary table strictly omitting internal risk distributions, C_data completeness indices, and vulnerability flags.
  - Interactive methodology explainer illustrating the 5-engine analytical framework (20% Cost, 25% Duplicate, 15% Delay, 20% Progress-Spend, 20% Visual Evidence).
  - Regulatory Safeguard Banner stating explicitly that VPS scores guide verification priority and **never constitute a finding of fraud or guilt**.

#### 3.2 Ministry Administrator (`NIRIKSHAN_ADMIN`)
- **Component:** `frontend/src/pages/dashboards/AdminDashboard.tsx`
- **Design Objective:** Command center oversight across national portfolio coverage and system health.
- **Key Features:**
  - Portfolio-wide metrics and real-time coverage gauge (assessed works vs total portfolio).
  - Critical verification queue highlighting works requiring urgent field audit attention.
  - Platform runtime health indicators (Spring Boot Gateway, AI Verification Engine, PostGIS database status).
  - All-district supervisory comparison table.
  - Fail-closed alert banner if nationwide entitlement is unconfigured on the backend.

#### 3.3 State Risk Analyst (`RISK_ANALYST`)
- **Component:** `frontend/src/pages/dashboards/AnalystDashboard.tsx`
- **Design Objective:** In-depth multi-engine anomaly triage, data completeness benchmarking, and statistical outlier identification.
- **Key Features:**
  - Multi-engine analytical weights card with clear scoring thresholds (LOW < 30, MODERATE 30–60, HIGH 60–80, CRITICAL ≥ 80).
  - Triage queue filterable by priority tier (ALL, CRITICAL, HIGH, MODERATE, LOW).
  - Mean Data Completeness Index ($C_{data}$) monitoring with evidence deficit tracking.
  - Cross-district vulnerability comparison within the analyst's state jurisdiction.

#### 3.4 District Reviewer (`DISTRICT_REVIEWER`)
- **Component:** `frontend/src/pages/dashboards/ReviewerDashboard.tsx`
- **Design Objective:** Operational district project monitoring, MB/bill reconciliation, and verification workflow management.
- **Key Features:**
  - Jurisdiction-locked statistics strictly matching authenticated district (e.g., Varanasi, UP).
  - Direct access to project dossiers, measurement books, and running bills.
  - Unassessed works tracking with one-click navigation to trigger AI evaluation.
  - Financial spend utilization tracking against sanctioned funds.

#### 3.5 Field Inspector (`FIELD_INSPECTOR`)
- **Component:** `frontend/src/pages/dashboards/InspectorDashboard.tsx`
- **Design Objective:** Mobile-first site inspection interface with large tap targets, offline-friendly checklist shells, and GPS evidence guidance.
- **Key Features:**
  - Assigned site visit cards displaying GPS coordinates and active MB status.
  - Construction stage observation selector (Excavation, Foundation, Superstructure, Roof Slab, Finishing).
  - Physical progress slider and field remarks input.
  - Geotagged photo capture shell with EXIF metadata preservation reminder.
  - **Fail-Closed Boundary:** Dossiers and analytics are intentionally restricted to maintain independent, un-biased physical verification.

---

### 4. Navigation & Fail-Closed Redirection

The navigation bar (`Navbar.tsx`) dynamically renders only the tabs permitted for the authenticated identity:
- If a user switches to `FIELD_INSPECTOR` or `GUEST` while viewing the Analytics tab, `App.tsx` immediately redirects them to the `dashboard` tab to avoid unauthorized access.
- Direct URL or client-side tampering is stopped by the Spring Boot backend (`ProjectSecurityService`), which returns `401 Unauthorized` or `403 Forbidden` if claims do not match the requested resource's jurisdiction.
