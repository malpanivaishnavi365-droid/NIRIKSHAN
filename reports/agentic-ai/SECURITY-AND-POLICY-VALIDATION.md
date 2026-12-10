# SECURITY AND POLICY VALIDATION REPORT

## 1. Enforced Policy & Security Controls
1. **Sensitive Cases Never Auto-Closed:** `PolicyEvaluation` flags bribery, corruption, fraud, harassment, collapse, and safety triggers (`sensitiveCase=true`, `autoClosePermitted=false`, `MANDATORY_HUMAN_REVIEW`).
2. **AI Never Auto-Rejects or Sanctions:** `autoRejectPermitted=false` in all policy outcomes; AI never modifies `sanction_orders`, `VPS`, or `DCI`.
3. **Confidence Gate:** `HIGH >= 0.85`, `MEDIUM >= 0.60`, `LOW < 0.60` (mandatory human review).
4. **RBAC & Jurisdiction Isolation:** All `/reviewer/agentic/**` endpoints require `@PreAuthorize("hasAnyRole('NIRIKSHAN_ADMIN', 'RISK_ANALYST', 'DISTRICT_REVIEWER')")` and `ProjectSecurityService.resolveCallerScope()`. `FIELD_INSPECTOR` and `GUEST` receive `403 Forbidden`; unauthenticated callers receive `401 Unauthorized`.
5. **Public Privacy & Observability Sanitization:** `tracer.py` and `AgenticGovernanceService.sanitizeText()` redact phone numbers and email addresses and truncate summaries; zero citizen contacts, tokens, or internal VPS/DCI are exposed.
