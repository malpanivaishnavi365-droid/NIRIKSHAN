# NIRIKSHAN (निरीक्षण) — Security Boundary & Authorization Review
## Comprehensive Defense-in-Depth & Fail-Closed Review

### 1. Architectural Security Principles
NIRIKSHAN adheres strictly to the **Fail-Closed Principle**:
1. When authentication is absent, expired, or malformed, requests fail immediately with HTTP `401 Unauthorized`.
2. When geographical jurisdiction claims (`district`, `state`, `nationwide_access`) are missing, contradictory, or mismatch target resources, requests fail with HTTP `403 Forbidden`.
3. Frontend route guards and role switchers provide ergonomic UI filtering only; all authorization decisions are authoritatively validated on the Spring Boot backend via `ProjectSecurityService`.

---

### 2. Multi-Tiered Role Boundaries

```
[ Request with JWT Bearer Token ]
              │
              ▼
   SecurityHeadersFilter (nosniff, DENY, CSP, HSTS, no-cache on APIs)
              │
              ▼
   CorrelationIdFilter (Establishes traceable X-Correlation-ID)
              │
              ▼
   Spring Security Filter Chain (Stateless, Method Security PreAuthorize)
              │
              ├── /health, /health/live, /health/ready -> PERMIT ALL
              ├── /swagger-ui/**, /v3/api-docs/**       -> PERMIT ALL
              └── All other endpoints                   -> AUTHENTICATED
                      │
                      ▼
            ProjectSecurityService (Resource-Level Geo-Fencing)
```

#### Detailed Boundary Matrix:
- **`GUEST`**:
  - Excluded from protected project dossiers, analytics, measurement books, milestone bills, and assessment triggering.
  - Permitted only on public transparency summaries and public map pins.
- **`FIELD_INSPECTOR`**:
  - Excluded from viewing AI risk scores, portfolio analytics, and contractor records to ensure completely unbiased on-site observation.
  - Authorized to submit field inspection observations (`/inspections/submit`) for their assigned jurisdiction.
- **`DISTRICT_REVIEWER`**:
  - Strictly locked to their assigned `district` and `state`.
  - Any request targeting projects outside their district results in an immediate fail-closed HTTP 403 Forbidden.
- **`RISK_ANALYST`**:
  - Scoped strictly to projects within their assigned `state`.
  - May access nationwide records only if the JWT explicitly contains the `nationwide_access: true` claim.
- **`NIRIKSHAN_ADMIN`**:
  - Nationwide access requires the backend property `nirikshan.security.authorization.admin-nationwide-access-enabled: true`.
  - If unconfigured, admin access strictly fails closed to prevent accidental privilege escalation.

---

### 3. Application Security Hardening Measures
- **CSV Injection Defense (CWE-1236)**: Implemented in `ReportingService.java`. Any cell starting with `=, +, -, @, \t, \r` is prefixed with `'` to neutralize formula execution in Microsoft Excel and LibreOffice Calc.
- **Directory Traversal Defense (CWE-22)**: Implemented in `LocalStorageService.java` and `FileValidationService.java`. Normalized canonical paths are verified against `rootLocation.startsWith()`; original filenames are sanitized to strip path separators and control characters.
- **MIME Spoofing Defense (CWE-434)**: Implemented in `FileValidationService.java`. Rejects files where magic byte signatures (`%PDF`, `FF D8 FF`, `89 50 4E 47`) do not correspond to permitted extensions (`pdf`, `jpg`, `jpeg`, `png`).
- **OWASP Response Headers**: Enforced across all endpoints via `SecurityHeadersFilter.java`:
  - `X-Content-Type-Options: nosniff`
  - `X-Frame-Options: DENY`
  - `Content-Security-Policy: default-src 'none'; frame-ancestors 'none'; sandbox`
  - `Cache-Control: no-store, no-cache, must-revalidate, private` on sensitive routes.
