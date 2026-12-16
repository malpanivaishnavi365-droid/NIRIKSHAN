import uuid
from fastapi import APIRouter, HTTPException, Query, status
from app.agents.intake_classifier import get_intake_engine_mode, run_intake_and_classification
from app.agents.policy_sla_verification import (
    compute_grievance_priority,
    evaluate_policy_gate,
    run_sla_prediction,
    run_verification_assistant,
)
from app.agents.rag_duplicate import VECTOR_INDEX, run_rag_and_duplicate_agents
from app.engines.orchestrator import run_assessment
from app.observability.tracer import SpanTimer, get_sanitized_traces, record_agent_span
from app.schemas.agentic import (
    CitizenIntakeOrchestrationResponse,
    CitizenIntakeRequest,
    InspectorAssistanceOutput,
    InspectorAssistanceRequest,
    PolicyEvaluationOutput,
    PolicyEvaluationRequest,
    SlaPredictionOutput,
    SlaPredictionRequest,
)
from app.schemas.assessment import ProjectAssessmentRequest, ProjectAssessmentResponse

api_router = APIRouter()


@api_router.get("/health", status_code=status.HTTP_200_OK, tags=["System"])
async def health_check():
    """Service health and readiness check."""
    return {
        "status": "UP",
        "service": "nirikshan-ai-service",
        "version": "0.2.0",
        "phase": "Production Verification + Shared Agentic AI Layer",
    }


@api_router.post(
    "/ai/assess-project",
    response_model=ProjectAssessmentResponse,
    status_code=status.HTTP_200_OK,
    tags=["Assessment"],
)
async def assess_project(request: ProjectAssessmentRequest):
    """Executes multi-engine project verification risk assessment (VPS + DCI)."""
    try:
        return run_assessment(request)
    except Exception as e:
        raise HTTPException(
            status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
            detail=f"Engine assessment failed: {str(e)}",
        )


@api_router.post(
    "/ai/agents/citizen-intake",
    response_model=CitizenIntakeOrchestrationResponse,
    status_code=status.HTTP_200_OK,
    tags=["Agentic AI"],
)
async def citizen_intake_orchestration(request: CitizenIntakeRequest):
    """Shared Intake, Classification, RAG Case Memory, Duplicate Detection, and Policy Gate."""
    trace_id = f"trace-{uuid.uuid4().hex[:12]}"

    t1 = SpanTimer()
    draft, classification = run_intake_and_classification(
        request.text,
        preferred_language=request.preferredLanguage,
        district=request.district,
        related_project_code=request.relatedProjectCode,
    )
    record_agent_span(
        trace_id, "IntakeAndClassificationAgent", t1.elapsed_ms(), "SUCCESS",
        confidence=classification.confidence,
        output_summary=f"lang={draft.detectedLanguage}, workflow={draft.workflowType}, cat={draft.category}",
    )

    t2 = SpanTimer()
    similar_cases, dup_result = run_rag_and_duplicate_agents(
        request.text, draft.category, request.district, draft.relatedProjectCode, request.existingRecords
    )
    record_agent_span(
        trace_id, "RagAndDuplicateAgent", t2.elapsed_ms(), "SUCCESS",
        retrieved_refs=[c.referenceId for c in similar_cases],
        output_summary=dup_result.similarityExplanation,
    )

    t3 = SpanTimer()
    policy = evaluate_policy_gate(
        PolicyEvaluationRequest(
            workflowType=draft.workflowType,
            category=draft.category,
            text=request.text,
            confidence=classification.confidence,
            evidenceCompleteness=0.7 if not draft.missingInformation else 0.4,
        )
    )
    record_agent_span(
        trace_id, "PolicyAgent", t3.elapsed_ms(), "SUCCESS",
        confidence=classification.confidence,
        policy_reason=policy.policyReason,
        output_summary=f"outcome={policy.outcome}, sensitive={policy.sensitiveCase}",
    )

    grievance_score, factors = compute_grievance_priority(
        draft.urgency, draft.estimatedPeopleAffected, policy.sensitiveCase, len(dup_result.relatedReferences)
    )

    stats = VECTOR_INDEX.stats()
    return CitizenIntakeOrchestrationResponse(
        traceId=trace_id,
        draft=draft,
        classification=classification,
        similarCases=similar_cases,
        duplicateAnalysis=dup_result,
        policyEvaluation=policy,
        grievancePriorityScore=grievance_score,
        grievancePriorityFactors=factors,
        ragEmbeddingDim=stats["embeddingDim"],
        ragIndexedCount=stats["indexedCases"],
        intakeEngineMode=get_intake_engine_mode(),
    )


@api_router.post(
    "/ai/agents/policy-evaluate",
    response_model=PolicyEvaluationOutput,
    status_code=status.HTTP_200_OK,
    tags=["Agentic AI"],
)
async def evaluate_policy(request: PolicyEvaluationRequest):
    return evaluate_policy_gate(request)


@api_router.post(
    "/ai/agents/inspector-assist",
    response_model=InspectorAssistanceOutput,
    status_code=status.HTTP_200_OK,
    tags=["Agentic AI"],
)
async def inspector_assist(request: InspectorAssistanceRequest):
    trace_id = f"trace-{uuid.uuid4().hex[:12]}"
    t = SpanTimer()
    result = run_verification_assistant(request)
    record_agent_span(
        trace_id, "VerificationIntelligenceAgent", t.elapsed_ms(), "SUCCESS",
        output_summary=f"workCode={request.workCode}, discrepancy={result.discrepancySeverity}",
    )
    return result


@api_router.post(
    "/ai/agents/sla-predict",
    response_model=SlaPredictionOutput,
    status_code=status.HTTP_200_OK,
    tags=["Agentic AI"],
)
async def sla_predict(request: SlaPredictionRequest):
    trace_id = f"trace-{uuid.uuid4().hex[:12]}"
    t = SpanTimer()
    result = run_sla_prediction(request)
    record_agent_span(
        trace_id, "PredictiveIntelligenceAgent", t.elapsed_ms(), "SUCCESS",
        confidence=result.confidence,
        output_summary=f"ref={request.referenceId}, risk={result.delayRisk}",
    )
    return result


@api_router.get("/ai/observability/traces", status_code=status.HTTP_200_OK, tags=["Observability"])
async def list_sanitized_traces(limit: int = Query(50, ge=1, le=200)):
    """Returns strictly sanitized read-only agent execution traces (no PII or tokens)."""
    return {"traces": get_sanitized_traces(limit)}


@api_router.get("/ai/agents/rag-stats", status_code=status.HTTP_200_OK, tags=["Agentic AI"])
async def get_rag_stats():
    """Returns 384d vector index statistics and active intake engine mode."""
    stats = VECTOR_INDEX.stats()
    stats["intakeEngineMode"] = get_intake_engine_mode()
    return stats
