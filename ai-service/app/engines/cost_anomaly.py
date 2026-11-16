"""Engine 1: Granular Cost Anomaly Detection Engine.

Analyzes claimed unit rates in Measurement Book (MB) entries against peer-group
statistical distributions (sample count, mean, stddev, median, IQR, SoR reference).
Cross-checks computed MB line-item amounts against project financial allocations.

Produces explainable, deterministic verification priority assessments and human
verification recommendations. Never asserts fraud, theft, or corruption conclusions.
"""

import math
from typing import Any, Dict, List, Optional
from app.schemas.assessment import (
    CostAnalysisItemInput,
    CostAnomalyEngineResult,
    CostFinding,
    FinancialsInput,
    ProjectMasterInput,
)

# Minimum peer cohort size required to establish a reliable statistical baseline
MIN_PEER_SAMPLE_COUNT = 10

# Z-score thresholds
Z_NORMAL_THRESHOLD = 1.50     # |Z| <= 1.50 represents normal expected distribution
Z_ELEVATED_THRESHOLD = 2.00   # Z > 2.00 triggers elevated unit rate risk finding
Z_SUB_BASELINE = -2.00        # Z < -2.00 indicates sub-baseline unit rate (quality risk)


def _calculate_confidence(sample_count: int) -> float:
    """Deterministic statistical confidence estimate based on peer cohort sample size."""
    if sample_count >= 100:
        return 0.94
    elif sample_count >= 50:
        return 0.88
    elif sample_count >= 20:
        return 0.78
    elif sample_count >= MIN_PEER_SAMPLE_COUNT:
        return 0.65
    return 0.50


def _score_rate_anomaly(z_score: float) -> float:
    """Deterministic piecewise mapping of Z-score to verification priority score [0.0, 100.0].

    - Z <= 0.0: Baseline rate or below (Score 10.0, unless Z < -2.0)
    - 0.0 < Z <= 1.5: Normal rate variation (Score 10.0 to 25.0)
    - 1.5 < Z <= 2.0: Mild deviation (Score 25.0 to 45.0)
    - 2.0 < Z <= 3.5: Significant rate elevation (Score 45.0 to 75.0; at Z=2.83 -> 62.0)
    - Z > 3.5: Severe rate elevation (Score 75.0 to 98.0)
    - Z < -2.0: Sub-baseline rate (Score 20.0 to 50.0)
    """
    if not math.isfinite(z_score):
        return 0.0

    if z_score <= 0.0:
        if z_score < Z_SUB_BASELINE:
            # Unusually low unit rate: quality or bid viability verification risk
            return round(min(50.0, 20.0 + (abs(z_score) - 2.0) * 10.0), 1)
        return 10.0

    if z_score <= Z_NORMAL_THRESHOLD:
        # Normal variation: [10.0, 25.0]
        return round(10.0 + (z_score / Z_NORMAL_THRESHOLD) * 15.0, 1)

    if z_score <= Z_ELEVATED_THRESHOLD:
        # Mild deviation: [25.0, 45.0]
        return round(25.0 + ((z_score - Z_NORMAL_THRESHOLD) / 0.50) * 20.0, 1)

    # Significant elevation (Z > 2.0):
    # Calibrated to produce score 62.0 at Z = 2.8341 as specified in ARCHITECTURE_NOTES.md
    # Formula: 45.0 + (z_score - 2.0) * 20.38
    score = 45.0 + (z_score - Z_ELEVATED_THRESHOLD) * 20.38
    return round(min(98.0, max(45.0, score)), 1)


def evaluate_cost_anomaly(
    items: Optional[List[CostAnalysisItemInput]] = None,
    project_master: Optional[ProjectMasterInput] = None,
    financials: Optional[FinancialsInput] = None,
) -> CostAnomalyEngineResult:
    """Engine 1: Granular Cost Anomaly Detection Engine.

    Evaluates itemized MB claimed rates against peer group statistics and
    verifies financial consistency against sanctioned project outlay.
    """
    if not items:
        return CostAnomalyEngineResult(
            engineName="Cost Anomaly Detection Engine",
            status="INSUFFICIENT_DATA",
            score=None,
            confidence=None,
            confidenceNote=None,
            limitations="No itemized Measurement Book records or peer-group rate distributions available.",
            findingCategory="INSUFFICIENT_DATA",
            explanation="No cost analysis items provided for evaluation.",
            observedValues=None,
            comparisonBasis="None available",
            humanVerificationRecommendation="Obtain itemized Measurement Book records and sanctioned rate schedules.",
            supportingEvidenceRefs=[],
            supportingProjectRefs=[],
            supportingRecordRefs=[],
            findings=[],
        )

    findings: List[CostFinding] = []
    evaluable_scores: List[float] = []
    evaluable_weights: List[float] = []
    evaluable_confidences: List[float] = []
    evidence_refs: List[str] = []

    for item in items:
        ref = item.evidenceRef or "unknown-evidence"
        evidence_refs.append(ref)

        # 1. Numerical input integrity & finite check
        if item.claimedRate is None or item.quantity is None:
            findings.append(
                CostFinding(
                    evidenceRef=ref,
                    itemCode=item.sorItemCode or "UNKNOWN",
                    category="INVALID_NUMERICAL_INPUT",
                    explanation=f"Item {item.sorItemCode} contains null rate or quantity.",
                    observedRate=0.0,
                    unitOfMeasure=item.unitOfMeasure or "",
                    comparisonBasis="Input validation check",
                    verificationRecommendation="Audit source Measurement Book entry for incomplete quantitative fields.",
                )
            )
            continue

        if not (isinstance(item.claimedRate, (int, float)) and isinstance(item.quantity, (int, float))):
            findings.append(
                CostFinding(
                    evidenceRef=ref,
                    itemCode=item.sorItemCode or "UNKNOWN",
                    category="INVALID_NUMERICAL_INPUT",
                    explanation=f"Item {item.sorItemCode} has non-numeric claimed rate or quantity.",
                    observedRate=0.0,
                    quantity=0.0,
                    unitOfMeasure=item.unitOfMeasure or "",
                    comparisonBasis="Input validation check",
                    verificationRecommendation="Audit source Measurement Book entry for invalid data types.",
                )
            )
            continue

        if not (math.isfinite(item.claimedRate) and math.isfinite(item.quantity)):
            findings.append(
                CostFinding(
                    evidenceRef=ref,
                    itemCode=item.sorItemCode or "UNKNOWN",
                    category="INVALID_NUMERICAL_INPUT",
                    explanation=f"Item {item.sorItemCode} has non-finite claimed rate ({item.claimedRate}) or quantity ({item.quantity}).",
                    observedRate=0.0,
                    quantity=0.0,
                    unitOfMeasure=item.unitOfMeasure or "",
                    comparisonBasis="Input validation check",
                    verificationRecommendation="Audit source Measurement Book entry for non-finite (NaN/Inf) numerical values.",
                )
            )
            continue

        if item.claimedRate <= 0.0 or item.quantity <= 0.0:
            findings.append(
                CostFinding(
                    evidenceRef=ref,
                    itemCode=item.sorItemCode or "UNKNOWN",
                    category="INVALID_NUMERICAL_INPUT",
                    explanation=f"Item {item.sorItemCode} has non-positive claimed rate ({item.claimedRate}) or quantity ({item.quantity}).",
                    observedRate=item.claimedRate,
                    quantity=item.quantity,
                    unitOfMeasure=item.unitOfMeasure or "",
                    comparisonBasis="Input validation check",
                    verificationRecommendation="Audit source Measurement Book entry for negative or zero numerical values.",
                )
            )
            continue

        computed_amount = round(item.quantity * item.claimedRate, 2)

        # 2. Peer group statistical comparability check
        stats = item.peerGroupStatistics
        if stats is None:
            findings.append(
                CostFinding(
                    evidenceRef=ref,
                    itemCode=item.sorItemCode,
                    category="INSUFFICIENT_PEER_DATA",
                    explanation=f"Item {item.sorItemCode} ({item.normalizedDescription}) has no peer group rate statistics available for comparison.",
                    observedRate=item.claimedRate,
                    quantity=item.quantity,
                    unitOfMeasure=item.unitOfMeasure,
                    computedAmount=computed_amount,
                    comparisonBasis="No peer group statistics provided",
                    verificationRecommendation="Collect district Schedule of Rates (SoR) and peer project data for this specification.",
                )
            )
            continue

        if stats.sampleCount < MIN_PEER_SAMPLE_COUNT:
            findings.append(
                CostFinding(
                    evidenceRef=ref,
                    itemCode=item.sorItemCode,
                    category="INSUFFICIENT_SAMPLE_SIZE",
                    explanation=(
                        f"Peer group for {item.sorItemCode} contains only {stats.sampleCount} samples "
                        f"(minimum {MIN_PEER_SAMPLE_COUNT} required for reliable statistical baseline)."
                    ),
                    observedRate=item.claimedRate,
                    cohortMeanRate=stats.meanRate if math.isfinite(stats.meanRate) else None,
                    cohortStdDev=stats.stdDevRate if math.isfinite(stats.stdDevRate) else None,
                    quantity=item.quantity,
                    unitOfMeasure=item.unitOfMeasure,
                    computedAmount=computed_amount,
                    comparisonBasis=f"Cohort sample count: {stats.sampleCount} (below threshold {MIN_PEER_SAMPLE_COUNT})",
                    verificationRecommendation="Expand cohort sample size across neighboring districts before drawing comparative conclusions.",
                )
            )
            continue

        if not (isinstance(stats.meanRate, (int, float)) and isinstance(stats.stdDevRate, (int, float))):
            findings.append(
                CostFinding(
                    evidenceRef=ref,
                    itemCode=item.sorItemCode,
                    category="INVALID_PEER_STATISTICS",
                    explanation=f"Peer group statistics for {item.sorItemCode} contain non-numeric mean or standard deviation.",
                    observedRate=item.claimedRate,
                    quantity=item.quantity,
                    unitOfMeasure=item.unitOfMeasure,
                    computedAmount=computed_amount,
                    comparisonBasis="Peer statistics sanity check",
                    verificationRecommendation="Recompute peer group statistics using cleaned and validated district SoR datasets.",
                )
            )
            continue

        if not (math.isfinite(stats.meanRate) and math.isfinite(stats.stdDevRate)):
            findings.append(
                CostFinding(
                    evidenceRef=ref,
                    itemCode=item.sorItemCode,
                    category="INVALID_PEER_STATISTICS",
                    explanation=f"Peer group statistics for {item.sorItemCode} contain non-finite mean ({stats.meanRate}) or standard deviation ({stats.stdDevRate}).",
                    observedRate=item.claimedRate,
                    quantity=item.quantity,
                    unitOfMeasure=item.unitOfMeasure,
                    computedAmount=computed_amount,
                    comparisonBasis="Peer statistics sanity check",
                    verificationRecommendation="Recompute peer group statistics ensuring finite numerical parameters.",
                )
            )
            continue

        if stats.stdDevRate <= 0.0 or stats.meanRate <= 0.0:
            findings.append(
                CostFinding(
                    evidenceRef=ref,
                    itemCode=item.sorItemCode,
                    category="INVALID_PEER_STATISTICS",
                    explanation=f"Peer group statistics for {item.sorItemCode} contain non-positive mean ({stats.meanRate}) or standard deviation ({stats.stdDevRate}).",
                    observedRate=item.claimedRate,
                    cohortMeanRate=stats.meanRate,
                    cohortStdDev=stats.stdDevRate,
                    quantity=item.quantity,
                    unitOfMeasure=item.unitOfMeasure,
                    computedAmount=computed_amount,
                    comparisonBasis="Peer statistics sanity check",
                    verificationRecommendation="Recompute peer group statistics using cleaned and validated district SoR datasets.",
                )
            )
            continue

        # 3. Statistical Z-Score and Rate Deviation Evaluation
        diff = item.claimedRate - stats.meanRate
        z_score = round(diff / stats.stdDevRate, 4)
        deviation_pct = round((diff / stats.meanRate) * 100.0, 2)
        comparison_basis = (
            f"{item.region} cohort ({stats.sampleCount} peer projects, {stats.selectionCriteria}, "
            f"mean: {stats.meanRate:,.2f}, stdDev: {stats.stdDevRate:,.2f})"
        )

        # 4. Financial allocation sanity check
        is_exceeding_sanction = False
        if financials and financials.sanctionedAmount is not None:
            if math.isfinite(financials.sanctionedAmount) and financials.sanctionedAmount > 0:
                if computed_amount > financials.sanctionedAmount:
                    is_exceeding_sanction = True

        # Determine finding classification
        if z_score > Z_ELEVATED_THRESHOLD:
            category = "ELEVATED_UNIT_RATE"
            explanation = (
                f"Claimed unit rate of {item.claimedRate:,.2f} {item.unitOfMeasure} for {item.sorItemCode} "
                f"({item.normalizedDescription}) is +{z_score:.2f} standard deviations above the district cohort mean of "
                f"{stats.meanRate:,.2f} {item.unitOfMeasure} (+{deviation_pct:.1f}% deviation)."
            )
            item_score = _score_rate_anomaly(z_score)
            rec = (
                f"Prioritize engineering verification of {item.specificationGrade or item.sorItemCode} specifications, "
                f"material delivery challans, and haulage lead distances to confirm justification for rate exceeding cohort mean."
            )
        elif z_score < Z_SUB_BASELINE:
            category = "SUB_BASELINE_UNIT_RATE"
            explanation = (
                f"Claimed unit rate of {item.claimedRate:,.2f} {item.unitOfMeasure} for {item.sorItemCode} "
                f"is {abs(z_score):.2f} standard deviations below the cohort mean of {stats.meanRate:,.2f} "
                f"{item.unitOfMeasure} ({deviation_pct:.1f}% deviation)."
            )
            item_score = _score_rate_anomaly(z_score)
            rec = "Verify material quality test reports and grade compliance to ensure specifications were not compromised to achieve lower unit cost."
        elif is_exceeding_sanction:
            category = "COST_EXCEEDS_SANCTION"
            explanation = (
                f"Computed amount for item {item.sorItemCode} ({computed_amount:,.2f}) exceeds the total "
                f"sanctioned amount of the project ({financials.sanctionedAmount:,.2f})."
            )
            item_score = 92.0
            rec = "Prioritize immediate technical inquiry into administrative sanction ceiling and revised cost estimates."
        else:
            category = "NORMAL_COST_ALIGNMENT"
            explanation = (
                f"Claimed rate of {item.claimedRate:,.2f} {item.unitOfMeasure} for {item.sorItemCode} "
                f"is within normal expected distribution (Z-score: {z_score:+.2f}, {deviation_pct:+.1f}% vs cohort mean of {stats.meanRate:,.2f})."
            )
            item_score = _score_rate_anomaly(z_score)
            rec = "Routine administrative audit; rate aligns with approved district peer distribution."

        confidence = _calculate_confidence(stats.sampleCount)

        findings.append(
            CostFinding(
                evidenceRef=ref,
                itemCode=item.sorItemCode,
                category=category,
                explanation=explanation,
                observedRate=item.claimedRate,
                cohortMeanRate=stats.meanRate,
                cohortStdDev=stats.stdDevRate,
                zScore=z_score,
                deviationPct=deviation_pct,
                quantity=item.quantity,
                unitOfMeasure=item.unitOfMeasure,
                computedAmount=computed_amount,
                comparisonBasis=comparison_basis,
                verificationRecommendation=rec,
            )
        )

        evaluable_scores.append(item_score)
        evaluable_weights.append(max(1.0, computed_amount))
        evaluable_confidences.append(confidence)

    # If no items had evaluable statistical peer data
    if not evaluable_scores:
        primary_finding = findings[0] if findings else None
        return CostAnomalyEngineResult(
            engineName="Cost Anomaly Detection Engine",
            status="INSUFFICIENT_DATA",
            score=None,
            confidence=None,
            confidenceNote=None,
            limitations="No comparable peer group statistics available with sufficient sample size.",
            findingCategory="INSUFFICIENT_DATA",
            explanation=primary_finding.explanation if primary_finding else "Items lack comparable peer data.",
            observedValues=None,
            comparisonBasis="No comparable peer data",
            humanVerificationRecommendation="Collect district Schedule of Rates (SoR) and peer project data before evaluation.",
            supportingEvidenceRefs=evidence_refs,
            supportingProjectRefs=[],
            supportingRecordRefs=[],
            findings=findings,
        )

    # Weighted aggregation across evaluable items
    total_weight = sum(evaluable_weights)
    weighted_score = sum(s * w for s, w in zip(evaluable_scores, evaluable_weights)) / total_weight
    final_score = round(min(100.0, max(0.0, weighted_score)), 1)

    weighted_conf = sum(c * w for c, w in zip(evaluable_confidences, evaluable_weights)) / total_weight
    final_confidence = round(weighted_conf, 2)

    # Determine dominant finding for engine-level summary
    category_priority = {
        "ELEVATED_UNIT_RATE": 4,
        "COST_EXCEEDS_SANCTION": 3,
        "SUB_BASELINE_UNIT_RATE": 2,
        "NORMAL_COST_ALIGNMENT": 1,
        "INSUFFICIENT_PEER_DATA": 0,
        "INSUFFICIENT_SAMPLE_SIZE": 0,
        "INVALID_NUMERICAL_INPUT": 0,
        "INVALID_PEER_STATISTICS": 0,
    }
    dominant_finding = max(findings, key=lambda f: category_priority.get(f.category, 0))

    # Construct limitations string matching ARCHITECTURE_NOTES.md specification
    if dominant_finding.cohortMeanRate is not None and dominant_finding.zScore is not None:
        sample_count = (
            dominant_finding.comparisonBasis.split(" ")[1]
            if "peer projects" in dominant_finding.comparisonBasis
            else "available"
        )
        limitations = (
            f"Peer group statistical sample count is {sample_count}. "
            f"Claimed rate is {dominant_finding.zScore:+.2f} Z-score above cohort mean."
        )
    else:
        limitations = "Cost analysis evaluated against available district peer rate distributions."

    observed_values = {
        "claimedRate": dominant_finding.observedRate,
        "quantity": dominant_finding.quantity,
        "unitOfMeasure": dominant_finding.unitOfMeasure,
        "computedAmount": dominant_finding.computedAmount,
    }
    if dominant_finding.cohortMeanRate is not None and math.isfinite(dominant_finding.cohortMeanRate):
        observed_values["cohortMeanRate"] = dominant_finding.cohortMeanRate
    if dominant_finding.cohortStdDev is not None and math.isfinite(dominant_finding.cohortStdDev):
        observed_values["cohortStdDev"] = dominant_finding.cohortStdDev
    if dominant_finding.zScore is not None and math.isfinite(dominant_finding.zScore):
        observed_values["zScore"] = dominant_finding.zScore
    if dominant_finding.deviationPct is not None and math.isfinite(dominant_finding.deviationPct):
        observed_values["deviationPct"] = dominant_finding.deviationPct

    return CostAnomalyEngineResult(
        engineName="Cost Anomaly Detection Engine",
        status="EVALUATED",
        score=final_score,
        confidence=final_confidence,
        confidenceNote="Illustrative/heuristic confidence estimate for synthetic testing.",
        limitations=limitations,
        findingCategory=dominant_finding.category,
        explanation=dominant_finding.explanation,
        observedValues=observed_values,
        comparisonBasis=dominant_finding.comparisonBasis,
        humanVerificationRecommendation=dominant_finding.verificationRecommendation,
        supportingEvidenceRefs=evidence_refs,
        supportingProjectRefs=[],
        supportingRecordRefs=[],
        findings=findings,
    )
