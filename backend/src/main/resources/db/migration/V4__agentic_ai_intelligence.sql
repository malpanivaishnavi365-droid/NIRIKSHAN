-- ==============================================================================
-- NIRIKSHAN V4: Agentic AI Intelligence, Policy, RAG, Duplicate Groups,
-- SLA Predictions, Citizen Disputes, and Sanitized Agent Observability.
--
-- NON-DESTRUCTIVE: Strictly creates new tables and indexes without altering V1-V3.
-- ==============================================================================

CREATE TABLE IF NOT EXISTS agent_execution_logs (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    trace_id VARCHAR(64) NOT NULL,
    agent_name VARCHAR(64) NOT NULL,
    actor_type VARCHAR(32) NOT NULL DEFAULT 'AI_SYSTEM',
    actor_id VARCHAR(150) NOT NULL,
    model_provider VARCHAR(100),
    confidence NUMERIC(4, 3),
    duration_ms BIGINT NOT NULL DEFAULT 0,
    target_entity_type VARCHAR(64),
    target_entity_id VARCHAR(128),
    decision_summary TEXT,
    policy_reason TEXT,
    backend_action VARCHAR(120),
    execution_result VARCHAR(32) NOT NULL,
    error_details TEXT,
    sanitized_payload JSONB,
    executed_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_agent_exec_trace ON agent_execution_logs (trace_id, executed_at DESC);
CREATE INDEX IF NOT EXISTS idx_agent_exec_target ON agent_execution_logs (target_entity_type, target_entity_id);

CREATE TABLE IF NOT EXISTS policy_evaluation_records (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    target_entity_type VARCHAR(64) NOT NULL,
    target_entity_id UUID NOT NULL,
    category VARCHAR(64) NOT NULL,
    confidence NUMERIC(4, 3) NOT NULL,
    confidence_band VARCHAR(32) NOT NULL,
    sensitive_case BOOLEAN NOT NULL DEFAULT FALSE,
    identity_protected BOOLEAN NOT NULL DEFAULT TRUE,
    evidence_completeness NUMERIC(4, 3) NOT NULL DEFAULT 0.0,
    outcome VARCHAR(64) NOT NULL,
    policy_reason TEXT NOT NULL,
    human_review_required BOOLEAN NOT NULL DEFAULT TRUE,
    evaluated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_policy_eval_target ON policy_evaluation_records (target_entity_type, target_entity_id);

CREATE TABLE IF NOT EXISTS grievance_incident_groups (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    root_reference_id VARCHAR(64) NOT NULL UNIQUE,
    category VARCHAR(64) NOT NULL,
    district VARCHAR(100) NOT NULL,
    similarity_explanation TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS grievance_group_members (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    group_id UUID NOT NULL REFERENCES grievance_incident_groups(id) ON DELETE CASCADE,
    member_type VARCHAR(32) NOT NULL,
    member_reference_id VARCHAR(64) NOT NULL,
    similarity_score NUMERIC(4, 3) NOT NULL,
    added_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_group_member UNIQUE (group_id, member_reference_id)
);

CREATE TABLE IF NOT EXISTS sla_prediction_records (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    target_entity_type VARCHAR(64) NOT NULL,
    target_entity_id UUID NOT NULL,
    reference_id VARCHAR(64) NOT NULL,
    deadline_at TIMESTAMPTZ NOT NULL,
    remaining_hours BIGINT NOT NULL,
    delay_risk VARCHAR(32) NOT NULL,
    predicted_bottleneck VARCHAR(200),
    recommended_escalation VARCHAR(200),
    explanation TEXT NOT NULL,
    confidence NUMERIC(4, 3),
    predicted_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_sla_pred_ref ON sla_prediction_records (reference_id, predicted_at DESC);

CREATE TABLE IF NOT EXISTS citizen_dispute_records (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    dispute_reference_id VARCHAR(64) NOT NULL UNIQUE,
    target_type VARCHAR(32) NOT NULL,
    target_reference_id VARCHAR(64) NOT NULL,
    dispute_reason TEXT NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'OPEN_REOPENED',
    routed_to_district VARCHAR(100),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    resolved_at TIMESTAMPTZ
);

CREATE INDEX IF NOT EXISTS idx_dispute_target_ref ON citizen_dispute_records (target_reference_id);
