from typing import List, Optional
from app.schemas.assessment import DuplicateCandidateProjectInput, EngineResult, ProjectMasterInput


def evaluate_duplicate_risk(
    project_master: ProjectMasterInput,
    candidates: List[DuplicateCandidateProjectInput],
) -> EngineResult:
    """Engine 2: NLP + GIS Duplicate Detection Stub (Phase 1 Baseline).

    Full S-BERT embeddings and Haversine/PostGIS spatial distance scoring planned for Phase 2.
    """
    if not candidates or not project_master.coordinates:
        return EngineResult(
            status="INSUFFICIENT_DATA",
            score=None,
            confidence=None,
            limitations="No geographic coordinates or candidate project descriptions available.",
            supportingEvidenceRefs=[],
            supportingProjectRefs=[],
            supportingRecordRefs=[],
        )

    # Phase 1 stub: Engine model not implemented
    candidate_refs = [c.candidateProjectId for c in candidates if c.candidateProjectId]
    return EngineResult(
        status="UNAVAILABLE",
        score=None,
        confidence=None,
        confidenceNote=None,
        limitations=f"Engine 2 (NLP + GIS Duplicate Detection) model pending Phase 2 implementation. Screened {len(candidates)} candidate project(s).",
        supportingEvidenceRefs=[],
        supportingProjectRefs=candidate_refs,
        supportingRecordRefs=[],
    )
