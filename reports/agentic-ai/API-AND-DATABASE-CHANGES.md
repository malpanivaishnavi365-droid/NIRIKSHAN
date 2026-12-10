# AGENTIC AI — API AND DATABASE CHANGES

## 1. Database Migration (`V4__agentic_ai_intelligence.sql`)
Non-destructive additive migration creating:
- `agent_execution_logs` (immutable agent trace & audit records)
- `policy_evaluation_records` (policy gate, sensitive flag, confidence band)
- `grievance_incident_groups` & `grievance_group_members` (duplicate grouping preserving individual records)
- `sla_prediction_records` (deadline, remaining hours, delay risk, bottleneck, escalation)
- `citizen_dispute_records` (dispute reference, reopened status, routed district)

## 2. AI Service Endpoints (`ai-service/app/api/router.py`)
- `POST /api/v1/ai/agents/citizen-intake` (Intake, Classification, RAG, Duplicate, Policy, Grievance Priority)
- `POST /api/v1/ai/agents/policy-evaluate`
- `POST /api/v1/ai/agents/inspector-assist`
- `POST /api/v1/ai/agents/sla-predict`
- `GET /api/v1/ai/observability/traces` (sanitized read-only traces)

## 3. Backend Endpoints (`backend/src/main/java/com/nirikshan/agentic/controller/`)
- `POST /api/v1/public/agentic/disputes` (citizen dispute + automatic case reopening)
- `GET /api/v1/public/agentic/observability` (sanitized read-only traces)
- `GET /api/v1/reviewer/agentic/disputes` (authenticated, jurisdiction-scoped)
- `POST /api/v1/reviewer/agentic/policy-evaluate` (authenticated, jurisdiction-scoped)
- `POST /api/v1/reviewer/agentic/sla` (authenticated, jurisdiction-scoped + escalation notification)
