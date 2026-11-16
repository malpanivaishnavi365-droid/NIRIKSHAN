from typing import List
from app.schemas.assessment import CostAnalysisItemInput, EngineResult, FinancialsInput


def evaluate_progress_spend_divergence(
    financials: FinancialsInput,
    items: List[CostAnalysisItemInput],
) -> EngineResult:
    """Engine 4: Progress vs Expenditure Consistency Stub (Phase 1 Baseline).

    Full MB-to-voucher discrepancy and disbursement divergence logic planned for Phase 2.
    """
    if financials.sanctionedAmount <= 0 or not items:
        return EngineResult(
            status="INSUFFICIENT_DATA",
            score=None,
            confidence=None,
            limitations="No billing vouchers or physical milestone percentages recorded.",
            supportingEvidenceRefs=[],
            supportingProjectRefs=[],
            supportingRecordRefs=[],
        )

    # Phase 1 stub: Engine model not implemented
    evidence_refs = [i.evidenceRef for i in items if i.evidenceRef]
    return EngineResult(
        status="UNAVAILABLE",
        score=None,
        confidence=None,
        confidenceNote=None,
        limitations=(
            f"Engine 4 (Progress vs Expenditure Consistency) model pending Phase 2 implementation. "
            f"Sanctioned: ₹{financials.sanctionedAmount:,.2f}, Expended: ₹{financials.cumulativeExpenditure:,.2f}."
        ),
        supportingEvidenceRefs=evidence_refs,
        supportingProjectRefs=[],
        supportingRecordRefs=[],
    )
