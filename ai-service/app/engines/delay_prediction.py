from typing import Optional
from app.schemas.assessment import EngineResult, ReportedContractorRecordInput, TimelineInput


def evaluate_delay_risk(
    timeline: Optional[TimelineInput],
    contractor: Optional[ReportedContractorRecordInput],
) -> EngineResult:
    """Engine 3: Delay & Milestone Prediction Stub (Phase 1 Baseline).

    Full survival analysis / LightGBM delay modeling planned for Phase 2.
    """
    if not timeline or not contractor:
        return EngineResult(
            status="INSUFFICIENT_DATA",
            score=None,
            confidence=None,
            limitations="Stipulated schedule or contractor workload data missing.",
            supportingEvidenceRefs=[],
            supportingProjectRefs=[],
            supportingRecordRefs=[],
        )

    # Phase 1 stub: Engine model not implemented
    supporting_records = [contractor.contractorRef] if contractor.contractorRef else []
    return EngineResult(
        status="UNAVAILABLE",
        score=None,
        confidence=None,
        confidenceNote=None,
        limitations=f"Engine 3 (Delay Prediction) model pending Phase 2 implementation. Contractor active projects: {contractor.reportedActiveConcurrentProjects}.",
        supportingEvidenceRefs=[],
        supportingProjectRefs=[],
        supportingRecordRefs=supporting_records,
    )
