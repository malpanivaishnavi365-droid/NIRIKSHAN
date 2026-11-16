from typing import List
from app.schemas.assessment import PhotoEvidenceInput, VisualEvidenceEngineResult


def evaluate_visual_evidence(photos: List[PhotoEvidenceInput]) -> VisualEvidenceEngineResult:
    """Engine 5: Decoupled Visual Evidence Analysis Stub (Phase 1 Baseline).

    Track A: EXIF consistency & perceptual hash collision check.
    Track B: CNN / ViT construction stage classification via secure stream token.
    Full model inference planned for Phase 2.
    """
    if not photos:
        return VisualEvidenceEngineResult(
            status="INSUFFICIENT_DATA",
            score=None,
            confidence=None,
            limitations="No site photographs uploaded for this project.",
            supportingEvidenceRefs=[],
            supportingProjectRefs=[],
            supportingRecordRefs=[],
            trackAMetadataConsistencyScore=None,
            trackBStageClassificationScore=None,
        )

    # Phase 1 stub: Engine model not implemented
    evidence_refs = [p.evidenceRef for p in photos if p.evidenceRef]
    return VisualEvidenceEngineResult(
        status="UNAVAILABLE",
        score=None,
        confidence=None,
        confidenceNote=None,
        limitations=f"Engine 5 (Decoupled Visual Evidence) model pending Phase 2 implementation. Received {len(photos)} photo record(s).",
        supportingEvidenceRefs=evidence_refs,
        supportingProjectRefs=[],
        supportingRecordRefs=[],
        trackAMetadataConsistencyScore=None,
        trackBStageClassificationScore=None,
    )
