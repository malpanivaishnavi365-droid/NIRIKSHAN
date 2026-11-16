from fastapi import APIRouter, HTTPException, status
from app.engines.orchestrator import run_assessment
from app.schemas.assessment import ProjectAssessmentRequest, ProjectAssessmentResponse

api_router = APIRouter()


@api_router.get("/health", status_code=status.HTTP_200_OK, tags=["System"])
async def health_check():
    """Service health and readiness check."""
    return {
        "status": "UP",
        "service": "nirikshan-ai-service",
        "version": "0.1.0",
        "phase": "Phase 1 Scaffolding"
    }


@api_router.post(
    "/ai/assess-project",
    response_model=ProjectAssessmentResponse,
    status_code=status.HTTP_200_OK,
    tags=["Assessment"]
)
async def assess_project(request: ProjectAssessmentRequest):
    """Executes multi-engine project verification risk assessment.

    Stateless endpoint called synchronously by Spring Boot backend.
    """
    try:
        response = run_assessment(request)
        return response
    except Exception as e:
        raise HTTPException(
            status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
            detail=f"Engine assessment failed: {str(e)}"
        )
