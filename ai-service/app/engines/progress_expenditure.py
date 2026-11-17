import math
from typing import Any, Dict, List, Optional, Union

from app.schemas.assessment import (
    CostAnalysisItemInput,
    EngineResult,
    FinancialsInput,
    ProgressExpenditureFinding,
    ProgressExpenditureEngineResult,
)

# ---------------------------------------------------------------------------
# Numerical Validation Utilities
# ---------------------------------------------------------------------------

def _is_finite_number(val: Any) -> bool:
    """Verifies that an input value is a finite integer or float.
    Rejects None, booleans, strings, NaN, +Inf, -Inf.
    """
    if val is None or isinstance(val, bool):
        return False
    if not isinstance(val, (int, float)):
        return False
    return math.isfinite(val)


def _safe_float(val: Any, default: float = 0.0) -> float:
    if _is_finite_number(val):
        return float(val)
    return default


# ---------------------------------------------------------------------------
# Engine 3: Progress–Expenditure Consistency Engine Implementation
# ---------------------------------------------------------------------------

def evaluate_progress_spend_divergence(
    financials: Optional[FinancialsInput],
    items: Optional[List[CostAnalysisItemInput]] = None,
) -> Union[ProgressExpenditureEngineResult, EngineResult]:
    """Engine 3: Progress–Expenditure Consistency Engine (Phase 2 Deterministic Baseline).

    Evaluates financial-to-physical execution consistency by comparing cumulative
    disbursements, claimed physical milestones, submitted running bill claims,
    and Measurement Book dimensional outlays.

    Produces transparent, non-accusatory verification signals for decision support.
    """
    items_list = items or []
    evidence_refs: List[str] = [i.evidenceRef for i in items_list if getattr(i, "evidenceRef", None)]

    # 1. Missing Financials Input Validation
    if not financials:
        return ProgressExpenditureEngineResult(
            status="INSUFFICIENT_DATA",
            score=None,
            confidence=None,
            confidenceNote=None,
            findingCategory="INSUFFICIENT_FINANCIAL_DATA",
            explanation="Financials record not provided in assessment request.",
            divergenceIndex=None,
            limitations="Missing financials input object.",
            humanVerificationRecommendation="Obtain administrative sanction order and financial ledger to establish budget baseline.",
            findings=[],
            supportingEvidenceRefs=[],
            supportingProjectRefs=[],
            supportingRecordRefs=[],
        )

    # 2. Finite Validation of Financial Inputs
    sanctioned = financials.sanctionedAmount
    if not _is_finite_number(sanctioned) or sanctioned <= 0.0:
        return ProgressExpenditureEngineResult(
            status="INSUFFICIENT_DATA",
            score=None,
            confidence=None,
            confidenceNote=None,
            findingCategory="INSUFFICIENT_FINANCIAL_DATA",
            explanation="Sanctioned project amount must be a positive finite value.",
            divergenceIndex=None,
            limitations="Non-positive, non-finite, or missing sanctionedAmount.",
            humanVerificationRecommendation="Verify administrative approval for sanctioned project outlay.",
            findings=[],
            supportingEvidenceRefs=evidence_refs,
            supportingProjectRefs=[],
            supportingRecordRefs=[],
        )

    cum_exp = _safe_float(financials.cumulativeExpenditure, 0.0)
    latest_bill = _safe_float(financials.latestBillClaimedAmount, 0.0)

    # Check for negative amounts
    if (
        (_is_finite_number(financials.cumulativeExpenditure) and financials.cumulativeExpenditure < 0.0)
        or (_is_finite_number(financials.latestBillClaimedAmount) and financials.latestBillClaimedAmount < 0.0)
        or (_is_finite_number(financials.claimedMilestonePct) and financials.claimedMilestonePct < 0.0)
    ):
        return ProgressExpenditureEngineResult(
            status="INSUFFICIENT_DATA",
            score=None,
            confidence=None,
            confidenceNote=None,
            findingCategory="INVALID_NUMERICAL_INPUT",
            explanation="Negative values detected in financial expenditure, bill amount, or milestone percentage.",
            divergenceIndex=None,
            limitations="Financial inputs cannot contain negative values.",
            humanVerificationRecommendation="Audit financial ledger and bill voucher entries for data entry errors.",
            findings=[
                ProgressExpenditureFinding(
                    category="INVALID_NUMERICAL_INPUT",
                    explanation="Negative financial or milestone value encountered.",
                    sanctionedAmount=sanctioned,
                    cumulativeExpenditure=cum_exp,
                    verificationRecommendation="Audit bill vouchers for negative values.",
                )
            ],
            supportingEvidenceRefs=evidence_refs,
            supportingProjectRefs=[],
            supportingRecordRefs=[],
        )

    # Check for complete absence of execution records
    if not items_list and cum_exp <= 0.0 and latest_bill <= 0.0:
        return ProgressExpenditureEngineResult(
            status="INSUFFICIENT_DATA",
            score=None,
            confidence=None,
            confidenceNote=None,
            findingCategory="INSUFFICIENT_FINANCIAL_DATA",
            explanation="No billing vouchers, cumulative disbursements, or Measurement Book items recorded.",
            divergenceIndex=None,
            limitations="Zero cumulative expenditure, zero latest bill, and empty Measurement Book items.",
            humanVerificationRecommendation="Confirm whether first running bill or initial Measurement Book entries have been recorded.",
            findings=[],
            supportingEvidenceRefs=[],
            supportingProjectRefs=[],
            supportingRecordRefs=[],
        )

    # 3. Measurement Book (MB) Item Analysis
    total_mb_value = 0.0
    invalid_item_found = False
    for item in items_list:
        q = getattr(item, "quantity", None)
        r = getattr(item, "claimedRate", None)
        if not _is_finite_number(q) or not _is_finite_number(r) or q <= 0.0 or r <= 0.0:
            invalid_item_found = True
            break
        total_mb_value += float(q) * float(r)

    if invalid_item_found:
        return ProgressExpenditureEngineResult(
            status="INSUFFICIENT_DATA",
            score=None,
            confidence=None,
            confidenceNote=None,
            findingCategory="INVALID_NUMERICAL_INPUT",
            explanation="Measurement Book line items contain non-finite, zero, or negative quantity or rate.",
            divergenceIndex=None,
            limitations="Invalid numerical values in costAnalysisItems.",
            humanVerificationRecommendation="Inspect Measurement Book folios to verify recorded measurements and applied rates.",
            findings=[],
            supportingEvidenceRefs=evidence_refs,
            supportingProjectRefs=[],
            supportingRecordRefs=[],
        )

    # 4. Expenditure and Progress Ratios
    exp_ratio = cum_exp / sanctioned
    has_milestone = _is_finite_number(financials.claimedMilestonePct)
    milestone_pct = min(100.0, max(0.0, float(financials.claimedMilestonePct))) if has_milestone else None
    prog_ratio = (milestone_pct / 100.0) if has_milestone else None

    # Calculate Divergence Index (Delta_PSD)
    divergence_index: Optional[float] = None
    if prog_ratio is not None:
        divergence_index = round(exp_ratio - prog_ratio, 4)

    # Extended bill fields if present
    passed_amount = (
        float(financials.latestBillPassedAmount)
        if _is_finite_number(getattr(financials, "latestBillPassedAmount", None))
        else None
    )
    bill_status = getattr(financials, "latestBillStatus", None)

    findings_list: List[ProgressExpenditureFinding] = []

    # 5. Determine Divergence Category & Component Score
    score = 0.0

    # Dimension A: Cumulative Expenditure Exceeds Total Sanction
    if cum_exp > sanctioned:
        finding_category = "EXPENDITURE_EXCEEDS_SANCTION"
        overrun_pct = ((cum_exp - sanctioned) / sanctioned) * 100.0
        score = min(95.0, 80.0 + min(15.0, overrun_pct))
        explanation = (
            f"Reported cumulative expenditure of ₹{cum_exp:,.2f} exceeds total sanctioned project outlay "
            f"(₹{sanctioned:,.2f}) by {overrun_pct:+.1f}%. Reported physical milestone claim: "
            f"{milestone_pct:.1f}%." if milestone_pct is not None else "unreported."
        )
        recommendation = (
            "Verify administrative approval for revised outlay and inspect treasury payment vouchers "
            "to substantiate reported expenditure exceeding initial sanction."
        )

    # Dimension B: Measurement Book Value Exceeds Total Sanction
    elif total_mb_value > sanctioned:
        finding_category = "MB_EXCEEDS_SANCTION"
        mb_overrun_pct = ((total_mb_value - sanctioned) / sanctioned) * 100.0
        # Base score starts at 45.0 for MB sanction overruns
        score = min(80.0, 45.0 + min(35.0, mb_overrun_pct * 0.8))
        explanation = (
            f"Reported cumulative expenditure (₹{cum_exp:,.2f} / {exp_ratio*100.0:.1f}%) aligns with reported "
            f"milestone claim ({milestone_pct:.1f}%), but calculated valuation of supplied Measurement Book line items "
            f"totals ₹{total_mb_value:,.2f}, exceeding total sanctioned outlay (₹{sanctioned:,.2f}) by {mb_overrun_pct:+.1f}%."
        )
        recommendation = (
            "Inspect physical Measurement Book folios to confirm engineer signatures, verify whether recorded "
            "quantities include un-deducted cumulative measurements from earlier bills, check claimed rates against "
            "approved Schedule of Rates (SoR), and verify competent authority approval for excess quantities."
        )

    # Dimension C: Expenditure Disproportionately Leads Physical Progress
    elif divergence_index is not None and divergence_index > 0.25:
        finding_category = "EXPENDITURE_LEADS_PROGRESS"
        # Spend substantially leads physical progress
        score = min(85.0, 40.0 + min(35.0, (divergence_index - 0.25) * 80.0))
        explanation = (
            f"Reported expenditure leads reported physical milestone claim: {exp_ratio*100.0:.1f}% of sanctioned budget "
            f"reported expended (₹{cum_exp:,.2f}), but claimed physical milestone is only {milestone_pct:.1f}% "
            f"(progress-spend divergence index: {divergence_index*100.0:+.1f}%)."
        )
        recommendation = (
            "Conduct joint physical site inspection to independently verify actual progress before releasing subsequent "
            "running bills; examine payment vouchers to determine if mobilization advance or unutilized materials explain the divergence."
        )

    # Dimension D: Moderate Expenditure Lead (0.15 < Delta <= 0.25)
    elif divergence_index is not None and divergence_index > 0.15:
        finding_category = "MODERATE_DIVERGENCE"
        score = 20.0 + ((divergence_index - 0.15) / 0.10) * 20.0
        explanation = (
            f"Moderate progress-spend divergence: {exp_ratio*100.0:.1f}% reported expended vs {milestone_pct:.1f}% claimed "
            f"physical milestone (divergence index: {divergence_index*100.0:+.1f}%). Reported cumulative spend: ₹{cum_exp:,.2f} of ₹{sanctioned:,.2f}."
        )
        recommendation = (
            "Reconcile running bill claims and payment vouchers with independent physical inspection reports at next milestone."
        )

    # Dimension E: Physical Progress Leads Expenditure (Unbilled or Delayed Disbursement)
    elif divergence_index is not None and divergence_index < -0.30:
        finding_category = "PROGRESS_LEADS_EXPENDITURE"
        score = min(40.0, 20.0 + min(20.0, (abs(divergence_index) - 0.30) * 40.0))
        explanation = (
            f"Reported physical progress claim leads recorded disbursements: {milestone_pct:.1f}% physical milestone claimed, "
            f"while reported cumulative expenditure is {exp_ratio*100.0:.1f}% (₹{cum_exp:,.2f} of ₹{sanctioned:,.2f})."
        )
        recommendation = (
            "Verify whether running account bills have been submitted by the contractor and are pending "
            "divisional verification or treasury processing."
        )

    # Dimension F: Progress and Expenditure Well-Aligned
    elif divergence_index is not None:
        finding_category = "PROGRESS_SPEND_ALIGNED"
        score = 5.0 if milestone_pct >= 100.0 else max(0.0, min(15.0, abs(divergence_index) * 60.0))
        explanation = (
            f"Reported expenditure ({exp_ratio*100.0:.1f}% / ₹{cum_exp:,.2f}) is consistent with reported "
            f"physical milestone claim ({milestone_pct:.1f}%). Progress-spend divergence index: {divergence_index*100.0:+.1f}%."
        )
        recommendation = (
            "Reported disbursements and claimed milestone are synchronized; recommend routine sample physical inspection "
            "to independently substantiate reported progress."
        )

    # Dimension G: Milestone Absent — Evaluate Outlay vs Sanction Ceiling Only
    else:
        if exp_ratio > 0.90:
            finding_category = "MODERATE_DIVERGENCE"
            score = 30.0
            explanation = (
                f"{exp_ratio*100.0:.1f}% of sanctioned budget reported expended (₹{cum_exp:,.2f} of ₹{sanctioned:,.2f}). "
                f"Physical milestone progress not reported in request."
            )
            recommendation = "Obtain physical inspection report or certified Measurement Book folios to verify physical status."
        else:
            finding_category = "PROGRESS_SPEND_ALIGNED"
            score = 10.0
            explanation = (
                f"Reported expenditure to date is ₹{cum_exp:,.2f} ({exp_ratio*100.0:.1f}% of sanctioned budget). "
                f"Physical progress updates not recorded."
            )
            recommendation = "Verify upcoming running bill submission and Measurement Book entries for milestone progress updates."

    # Dimension H: Running Bill Claim Exceeds MB Items
    if latest_bill > 0.0 and total_mb_value > 0.0 and latest_bill > total_mb_value * 1.05:
        bill_mb_gap = latest_bill - total_mb_value
        score = min(85.0, score + 15.0)
        explanation += (
            f" Claimed running bill (₹{latest_bill:,.2f}) exceeds calculated valuation of supplied Measurement Book line items "
            f"(₹{total_mb_value:,.2f}) by ₹{bill_mb_gap:,.2f} (note: assessment request lacks bill-to-MB item linkage mappings)."
        )
        recommendation += " Check for unmeasured line items in current running bill against certified Measurement Book folios."

    # Dimension I: Bill Deductions Applied (Passed < Claimed)
    if passed_amount is not None and passed_amount < latest_bill:
        deductions = latest_bill - passed_amount
        explanation += f" Divisional accounts passed ₹{passed_amount:,.2f} after statutory deductions of ₹{deductions:,.2f}."

    findings_list.append(
        ProgressExpenditureFinding(
            category=finding_category,
            explanation=explanation,
            sanctionedAmount=sanctioned,
            cumulativeExpenditure=cum_exp,
            expenditureRatio=round(exp_ratio, 4),
            claimedMilestonePct=milestone_pct,
            progressRatio=round(prog_ratio, 4) if prog_ratio is not None else None,
            divergenceIndex=divergence_index,
            totalMbValue=round(total_mb_value, 2) if total_mb_value > 0.0 else None,
            latestBillClaimed=latest_bill if latest_bill > 0.0 else None,
            latestBillPassed=passed_amount,
            verificationRecommendation=recommendation,
        )
    )

    # 6. Confidence Calibration (Reflecting Input Completeness vs Evidentiary Provenance)
    # Note: Confidence reflects completeness of available input fields, conservatively capped
    # at 0.70 because inputs remain self-reported scalar claims lacking transactional payment vouchers,
    # independent inspection reports, or bill-to-MB line-item linkage mappings.
    if has_milestone and items_list and cum_exp > 0.0:
        confidence = 0.70
        confidence_note = (
            "Conservative confidence (0.70): Input fields are complete for aggregate comparison, "
            "but remain self-reported scalar assertions lacking transactional payment vouchers, "
            "independent site inspection reports, or bill-to-MB line-item linkage mappings."
        )
    elif has_milestone and cum_exp > 0.0:
        confidence = 0.55
        confidence_note = (
            "Restrained confidence (0.55): Evaluated on reported expenditure and claimed milestone; "
            "Measurement Book line items not supplied."
        )
    else:
        confidence = 0.40
        confidence_note = (
            "Low confidence (0.40): Evaluated on reported financial outlay alone; "
            "physical milestone and Measurement Book items unrecorded."
        )

    observed_values: Dict[str, Any] = {
        "sanctionedAmount": sanctioned,
        "cumulativeExpenditure": cum_exp,
        "latestBillClaimedAmount": latest_bill,
        "latestBillPassedAmount": passed_amount,
        "latestBillStatus": bill_status,
        "claimedMilestonePct": milestone_pct,
        "expenditureRatio": round(exp_ratio, 4),
        "progressRatio": round(prog_ratio, 4) if prog_ratio is not None else None,
        "divergenceIndex": divergence_index,
        "totalMbValue": round(total_mb_value, 2),
        "mbItemsCount": len(items_list),
    }

    final_score = round(min(100.0, max(0.0, score)), 2)

    limitations_text = (
        "Evaluated on unverified, self-reported scalar data. "
        "Assessment request lacks transactional payment voucher records (treasury disbursements unconfirmed), "
        "independent physical inspection reports (on-site execution unverified), "
        "and bill-to-MB line-item linkage mappings (aggregate comparison only; does not confirm prior measurement deductions)."
    )

    return ProgressExpenditureEngineResult(
        status="EVALUATED",
        score=final_score,
        confidence=confidence,
        confidenceNote=confidence_note,
        findingCategory=finding_category,
        explanation=explanation,
        divergenceIndex=divergence_index,
        observedValues=observed_values,
        comparisonBasis="Reported cumulative expenditure and running bill claims vs reported physical milestones and supplied Measurement Book line-item quantities and rates (unverified scalar assertions).",
        humanVerificationRecommendation=recommendation,
        limitations=limitations_text,
        findings=findings_list,
        supportingEvidenceRefs=evidence_refs,
        supportingProjectRefs=[],
        supportingRecordRefs=[],
    )
