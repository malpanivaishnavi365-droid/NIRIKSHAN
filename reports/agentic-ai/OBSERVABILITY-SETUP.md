# OBSERVABILITY SETUP & SANITIZED TRACE ARCHITECTURE

- **Shared Tracer:** `ai-service/app/observability/tracer.py` records per-agent spans (`traceId`, `agentName`, `durationMs`, `status`, `confidence`, `policyReason`, `retrievedRefs`, `outputSummary`) with regex PII redaction (`[REDACTED_PHONE]`, `[REDACTED_EMAIL]`).
- **Langfuse Adapter:** Detects `LANGFUSE_PUBLIC_KEY` and `LANGFUSE_SECRET_KEY` environment variables without requiring paid subscriptions or external credentials during local verification.
- **Persistent Backend Logs:** `AgentExecutionLog` (`agent_execution_logs` in `V4__agentic_ai_intelligence.sql`) stores sanitized execution records for `ActionAgent` and `PolicyAgent`.
- **UI View:** `frontend/src/pages/ObservabilityPage.tsx` (`?tab=observability`, accessible via footer link) renders read-only sanitized traces with zero PII, tokens, or internal VPS/DCI.
