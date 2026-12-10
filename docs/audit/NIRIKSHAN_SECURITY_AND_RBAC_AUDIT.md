# NIRIKSHAN — SECURITY ARCHITECTURE, RBAC ENFORCEMENT & PUBLIC DATA ISOLATION AUDIT

**Document ID:** `NIR-SEC-001`  
**Audit Date:** 2026-12-09  
**Security Standard:** Fail-Closed Zero-Trust Government Application Security  
**Evaluated Commit:** `6c48a65f63cdd79c867aed7f7ec702b4dfe22a18` (+ working tree fixes)

---

## 1. Executive Summary

Backend authorization in NIRIKSHAN is implemented via Spring Security 6 (`SecurityConfig.java`), OAuth2 Resource Server JWT decoding (`JwtRoleConverter.java`), and fail-closed resource-level geographic guards (`ProjectSecurityService.java`).

### Key Verified Security Findings
1. **Fail-Closed Default Filter Chain (`SecurityConfig.java`):** Only `/actuator/health/**`, `/actuator/info`, `/swagger-ui/**`, `/swagger-ui.html`, `/v3/api-docs/**`, `/health`, `/health/live`, and `/health/ready` are `permitAll()`. All other endpoints require a valid JWT (`anyRequest().authenticated()`).
2. **Fail-Closed `JwtDecoder` (`SecurityConfig.java`):** If neither `jwk-set-uri` nor `issuer-uri` is configured (and `local-demo` profile is inactive), all token decode attempts throw `BadJwtException` (HTTP 401).
3. **Demo Profile Guard (`LocalDemoJwtDecoderConfig.java`):** Active only when `@Profile("local-demo")` AND `nirikshan.security.mock-jwt-enabled=true`; refuses startup if any active profile contains `prod`, `staging`, or `live`.
4. **Fail-Closed Geographic Scope (`ProjectSecurityService.java`):**
   - `ROLE_NIRIKSHAN_ADMIN`: requires `nirikshan.security.authorization.admin-nationwide-access-enabled=true` (defaults to `false`).
   - `ROLE_RISK_ANALYST`: nationwide if `nationwide_access` claim is `true`/`NATIONWIDE`/`ALL`; otherwise requires matching `state` claim.
   - `ROLE_DISTRICT_REVIEWER`: requires matching `district` and `state` claims (case-insensitive).
   - `ROLE_FIELD_INSPECTOR` and `ROLE_GUEST`: `resolveCallerScope` returns `isAuthorized = false`; `canAccessProject` returns `false`.
   - Conflicting multi-role tokens (`authorizedRoleCount != 1`) are rejected.

---

## 2. Confirmed Security Gaps & Remediations

| Finding | Severity | Status | Details |
|---|---|---|---|
| **AuditController missing `scope.isAuthorized()` check** | High | **Fixed** | Added `if (!scope.isAuthorized()) throw new AccessDeniedException(...)` in `AuditController.java` so unauthorized/unconfigured admins cannot query unfiltered audit events. |
| **CORS `allowedMethods` missing `PATCH`** | Low | **Fixed** | Added `"PATCH"` to `SecurityConfig.corsConfigurationSource()` to support `NotificationController` `PATCH /{id}/read`. |
| **Frontend `ProjectMapPage.tsx` leaked AI halos to `FIELD_INSPECTOR`** | Medium | **Fixed** | Restricted `isPrivilegedUser` to exclude `FIELD_INSPECTOR` and hid internal dossier buttons on the map for `FIELD_INSPECTOR`. |
| **Frontend `getActiveUser()` defaults to `admin_nationwide`** | Medium | Open (UX/Demo) | When `localStorage` is empty, `frontend/src/api/client.ts` defaults to `PRESET_USERS.admin_nationwide` instead of `guest_public`. |
| **FieldInspectionController does not enforce `scope.isAuthorized()`** | Medium | Open | `ProjectSecurityService.resolveCallerScope()` returns `isAuthorized=false` for `FIELD_INSPECTOR` by design; `FieldInspectionController` needs a dedicated inspector-jurisdiction check against `projects.district` in DB. |
| **NotificationController lacks `@PreAuthorize` & ownership check** | Medium | Open | Any authenticated user can list or mark notifications read without actor ownership validation. |
| **Public Citizen Portal has no unauthenticated backend API** | Medium | Open | `GUEST` requests to `/api/v1/projects` receive `401 Unauthorized` and fall back to `CANONICAL_PUBLIC_PROJECTS` in the frontend. |
