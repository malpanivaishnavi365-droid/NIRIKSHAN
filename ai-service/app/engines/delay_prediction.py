import math
from datetime import date, datetime
from typing import Any, Dict, List, Optional, Union

from app.schemas.assessment import (
    DelayFinding,
    DelayPredictionEngineResult,
    EngineResult,
    FinancialsInput,
    ReportedContractorRecordInput,
    TimelineInput,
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


def _safe_int(val: Any, default: int = 0) -> int:
    if _is_finite_number(val):
        return int(val)
    return default


def _parse_date(val: Any) -> Optional[date]:
    if val is None:
        return None
    if isinstance(val, date) and not isinstance(val, datetime):
        return val
    if isinstance(val, datetime):
        return val.date()
    if isinstance(val, str):
        try:
            return date.fromisoformat(val)
        except (ValueError, TypeError):
            return None
    return None


# ---------------------------------------------------------------------------
# Engine 2: Delay Prediction Engine Implementation
# ---------------------------------------------------------------------------

def evaluate_delay_risk(
    timeline: Optional[TimelineInput],
    contractor: Optional[ReportedContractorRecordInput] = None,
    financials: Optional[FinancialsInput] = None,
) -> Union[DelayPredictionEngineResult, EngineResult]:
    """Engine 2: Delay Prediction Engine (Phase 2 Deterministic Rule-Based Baseline).

    Estimates schedule slippage risk and overdue status using stipulated contract
    schedules, elapsed duration, observed physical milestone progress, and contractor
    workload commitments.

    Produces objective, transparent decision-support indicators without asserting
    project failure or misconduct.
    """
    supporting_records: List[str] = []
    if contractor and contractor.contractorRef:
        supporting_records.append(contractor.contractorRef)

    # 1. Missing or Insufficient Timeline Validation
    if not timeline:
        return DelayPredictionEngineResult(
            status="INSUFFICIENT_DATA",
            score=None,
            confidence=None,
            confidenceNote=None,
            findingCategory="INSUFFICIENT_SCHEDULE_DATA",
            explanation="Stipulated schedule record not provided in assessment request.",
            limitations="Missing timeline input object.",
            humanVerificationRecommendation="Obtain copy of administrative approval and work order to establish contract schedule.",
            findings=[],
            supportingEvidenceRefs=[],
            supportingProjectRefs=[],
            supportingRecordRefs=supporting_records,
        )

    sanction_date = _parse_date(timeline.sanctionDate)
    stipulated_completion = _parse_date(timeline.stipulatedCompletionDate)
    evaluation_date = _parse_date(timeline.evaluationDate) or date.today()

    if not sanction_date or not stipulated_completion:
        return DelayPredictionEngineResult(
            status="INSUFFICIENT_DATA",
            score=None,
            confidence=None,
            confidenceNote=None,
            findingCategory="INSUFFICIENT_SCHEDULE_DATA",
            explanation="Stipulated schedule dates incomplete: sanctionDate and stipulatedCompletionDate are required.",
            limitations="Missing or unparseable sanctionDate or stipulatedCompletionDate.",
            humanVerificationRecommendation="Verify sanction order and contract agreement for binding schedule dates.",
            findings=[],
            supportingEvidenceRefs=[],
            supportingProjectRefs=[],
            supportingRecordRefs=supporting_records,
        )

    # 2. Contradictory or Invalid Date Sequence Validation
    if stipulated_completion < sanction_date:
        return DelayPredictionEngineResult(
            status="INSUFFICIENT_DATA",
            score=None,
            confidence=None,
            confidenceNote=None,
            findingCategory="INVALID_DATE_SEQUENCE",
            explanation=f"Contradictory schedule: stipulated completion date ({stipulated_completion}) precedes sanction date ({sanction_date}).",
            limitations="Stipulated completion precedes sanction date; impossible allocated duration.",
            humanVerificationRecommendation="Audit project sanction order and work order files to resolve contradictory schedule dates.",
            findings=[
                DelayFinding(
                    category="INVALID_DATE_SEQUENCE",
                    explanation=f"Stipulated completion date ({stipulated_completion}) is earlier than sanction date ({sanction_date}).",
                    verificationRecommendation="Audit administrative approval records for chronological consistency.",
                )
            ],
            supportingEvidenceRefs=[],
            supportingProjectRefs=[],
            supportingRecordRefs=supporting_records,
        )

    if evaluation_date < sanction_date:
        return DelayPredictionEngineResult(
            status="INSUFFICIENT_DATA",
            score=None,
            confidence=None,
            confidenceNote=None,
            findingCategory="INVALID_DATE_SEQUENCE",
            explanation=f"Evaluation date ({evaluation_date}) precedes project sanction date ({sanction_date}).",
            limitations="Evaluation date is prior to project commencement.",
            humanVerificationRecommendation="Ensure evaluation date corresponds to project execution period.",
            findings=[
                DelayFinding(
                    category="INVALID_DATE_SEQUENCE",
                    explanation=f"Evaluation date ({evaluation_date}) occurs prior to sanction date ({sanction_date}).",
                    verificationRecommendation="Adjust assessment execution date to active project lifecycle.",
                )
            ],
            supportingEvidenceRefs=[],
            supportingProjectRefs=[],
            supportingRecordRefs=supporting_records,
        )

    # 3. Schedule Duration Metrics
    allocated_days = (stipulated_completion - sanction_date).days
    if allocated_days <= 0:
        return DelayPredictionEngineResult(
            status="INSUFFICIENT_DATA",
            score=None,
            confidence=None,
            confidenceNote=None,
            findingCategory="INVALID_DATE_SEQUENCE",
            explanation="Calculated project duration is zero or negative days.",
            limitations="Zero or negative allocated duration.",
            humanVerificationRecommendation="Verify contract duration stipulated in work order.",
            findings=[],
            supportingEvidenceRefs=[],
            supportingProjectRefs=[],
            supportingRecordRefs=supporting_records,
        )

    # Use timeline daysElapsed if validly populated, else derive from calendar dates
    if _is_finite_number(timeline.daysElapsed) and timeline.daysElapsed >= 0:
        elapsed_days = int(timeline.daysElapsed)
    else:
        elapsed_days = (evaluation_date - sanction_date).days

    remaining_days = (stipulated_completion - evaluation_date).days
    time_elapsed_ratio = elapsed_days / allocated_days

    # 4. Progress / Milestone Analysis
    milestone_pct: Optional[float] = None
    if financials and _is_finite_number(financials.claimedMilestonePct):
        milestone_pct = max(0.0, min(100.0, float(financials.claimedMilestonePct)))

    # 5. Contractor Workload & History Metrics
    active_projects = 0
    avg_delay_days = 0.0
    defect_notices = 0
    has_contractor_record = False

    if contractor:
        if _is_finite_number(contractor.reportedActiveConcurrentProjects):
            active_projects = max(0, int(contractor.reportedActiveConcurrentProjects))
            has_contractor_record = True
        if _is_finite_number(contractor.historicalAverageDelayDays):
            avg_delay_days = max(0.0, float(contractor.historicalAverageDelayDays))
            has_contractor_record = True
        if _is_finite_number(contractor.recordedDefectNotices):
            defect_notices = max(0, int(contractor.recordedDefectNotices))
            has_contractor_record = True

    # 6. Evaluate Project Status & Schedule Risk
    is_overdue = evaluation_date > stipulated_completion
    overdue_days = max(0, (evaluation_date - stipulated_completion).days) if is_overdue else 0

    findings_list: List[DelayFinding] = []

    # Case A: Completed Project
    if milestone_pct is not None and milestone_pct >= 100.0:
        finding_category = "ON_SCHEDULE"
        score = 5.0  # Minimal baseline score for verified completed project
        explanation = (
            f"Project reported 100.0% physical milestone completion. "
            f"Allocated contract duration: {allocated_days} days."
        )
        recommendation = "Verify final completion certificate and joint inspection handover documentation."
        findings_list.append(
            DelayFinding(
                category=finding_category,
                explanation=explanation,
                daysElapsed=elapsed_days,
                totalAllocatedDays=allocated_days,
                scheduleProgressRatio=1.0,
                observedMilestonePct=100.0,
                slippageDaysEstimate=0.0,
                contractorActiveWorkload=active_projects if has_contractor_record else None,
                contractorPastDelayAvgDays=avg_delay_days if has_contractor_record else None,
                verificationRecommendation=recommendation,
            )
        )

    # Case B: Project is Overdue (Past stipulated completion date with progress < 100%)
    elif is_overdue:
        finding_category = "CRITICAL_DELAY_OVERDUE"
        # Overdue baseline starts at 70.0
        overdue_factor = min(20.0, (overdue_days / allocated_days) * 40.0)
        progress_lag = 1.0 - ((milestone_pct / 100.0) if milestone_pct is not None else 0.5)
        progress_factor = progress_lag * 10.0
        raw_score = 70.0 + overdue_factor + progress_factor

        # Workload modifier
        workload_adj = 0.0
        if active_projects >= 8:
            workload_adj += 5.0
        if avg_delay_days >= 30.0:
            workload_adj += 5.0
        if defect_notices >= 1:
            workload_adj += 3.0

        score = min(95.0, raw_score + workload_adj)

        progress_str = f"{milestone_pct:.1f}%" if milestone_pct is not None else "unreported"
        explanation = (
            f"Project is overdue by {overdue_days} days beyond stipulated completion date ({stipulated_completion}). "
            f"Elapsed duration: {elapsed_days} days vs allocated {allocated_days} days. "
            f"Observed physical milestone progress: {progress_str}."
        )
        if has_contractor_record and active_projects >= 5:
            explanation += f" Contractor manages {active_projects} active concurrent projects (past delay avg: {avg_delay_days:.1f} days)."

        recommendation = (
            f"Conduct urgent field inspection to assess physical status on ground; verify whether "
            f"formal time extension was granted by District Authority for {overdue_days} overdue days."
        )

        findings_list.append(
            DelayFinding(
                category=finding_category,
                explanation=explanation,
                daysElapsed=elapsed_days,
                totalAllocatedDays=allocated_days,
                scheduleProgressRatio=round(time_elapsed_ratio, 3),
                observedMilestonePct=milestone_pct,
                slippageDaysEstimate=float(overdue_days),
                contractorActiveWorkload=active_projects if has_contractor_record else None,
                contractorPastDelayAvgDays=avg_delay_days if has_contractor_record else None,
                verificationRecommendation=recommendation,
            )
        )

    # Case C: Project In Progress (evaluation_date <= stipulated_completion)
    else:
        # Evaluate divergence between elapsed duration and reported progress
        if milestone_pct is not None:
            progress_ratio = milestone_pct / 100.0
            schedule_gap = time_elapsed_ratio - progress_ratio

            # Estimated slippage in days based on current pace
            if progress_ratio > 0.0:
                implied_total_days = elapsed_days / progress_ratio
                slippage_days = max(0.0, implied_total_days - allocated_days)
            else:
                slippage_days = float(elapsed_days) if elapsed_days > 30 else 0.0

            if schedule_gap > 0.35:
                # Substantial milestone lag
                finding_category = "SCHEDULE_SLIPPAGE_RISK"
                base_score = 50.0 + min(15.0, (schedule_gap - 0.35) * 50.0)
            elif schedule_gap > 0.15:
                # Moderate milestone lag
                finding_category = "MODERATE_SCHEDULE_RISK"
                base_score = 25.0 + ((schedule_gap - 0.15) / 0.20) * 20.0
            elif schedule_gap > 0.05:
                # Minor lag
                finding_category = "MODERATE_SCHEDULE_RISK"
                base_score = 15.0 + (schedule_gap / 0.15) * 10.0
            else:
                # On schedule or ahead of schedule
                finding_category = "ON_SCHEDULE"
                base_score = max(0.0, schedule_gap * 50.0)

            # Workload / history adjustment
            contractor_adj = 0.0
            if active_projects >= 8:
                contractor_adj += 8.0
            elif active_projects >= 5:
                contractor_adj += 4.0

            if avg_delay_days >= 30.0:
                contractor_adj += 6.0
            elif avg_delay_days >= 15.0:
                contractor_adj += 3.0

            if defect_notices >= 2:
                contractor_adj += 4.0
            elif defect_notices >= 1:
                contractor_adj += 2.0

            contractor_adj = min(15.0, contractor_adj)
            score = min(85.0, max(0.0, base_score + contractor_adj))

            explanation = (
                f"{time_elapsed_ratio*100.0:.1f}% of allocated project duration elapsed ({elapsed_days}/{allocated_days} days) "
                f"with {milestone_pct:.1f}% physical milestone claimed (schedule gap: {schedule_gap*100.0:+.1f}%). "
                f"{remaining_days} days remaining before stipulated completion ({stipulated_completion})."
            )
            if has_contractor_record and active_projects >= 5:
                explanation += f" Contractor manages {active_projects} active concurrent projects with {avg_delay_days:.1f} days past delay average."

            if finding_category == "SCHEDULE_SLIPPAGE_RISK":
                recommendation = (
                    f"Review execution velocity with implementing agency; critical slippage risk identified "
                    f"with {remaining_days} days remaining to achieve {100.0 - milestone_pct:.1f}% remaining work."
                )
            elif finding_category == "MODERATE_SCHEDULE_RISK":
                recommendation = (
                    f"Verify upcoming milestone schedule against Measurement Book entries to ensure timely completion."
                )
            else:
                recommendation = "Physical milestone pace is consistent with stipulated contract timeline."

            findings_list.append(
                DelayFinding(
                    category=finding_category,
                    explanation=explanation,
                    daysElapsed=elapsed_days,
                    totalAllocatedDays=allocated_days,
                    scheduleProgressRatio=round(time_elapsed_ratio, 3),
                    observedMilestonePct=milestone_pct,
                    slippageDaysEstimate=round(slippage_days, 1),
                    contractorActiveWorkload=active_projects if has_contractor_record else None,
                    contractorPastDelayAvgDays=avg_delay_days if has_contractor_record else None,
                    verificationRecommendation=recommendation,
                )
            )

        else:
            # Milestone progress missing — evaluate timeline progression alone without assuming delay
            # Rule 3: Do not treat missing updates alone as proof of delay.
            if time_elapsed_ratio > 0.85:
                finding_category = "MODERATE_SCHEDULE_RISK"
                score = 30.0
                explanation = (
                    f"{time_elapsed_ratio*100.0:.1f}% of allocated duration elapsed ({elapsed_days}/{allocated_days} days), "
                    f"with {remaining_days} days remaining. Milestone progress percentage not reported."
                )
                recommendation = "Obtain updated physical progress report or Measurement Book entry from Junior Engineer."
            else:
                finding_category = "ON_SCHEDULE"
                score = 10.0
                explanation = (
                    f"Project timeline is within active duration ({elapsed_days}/{allocated_days} days elapsed). "
                    f"Progress updates not yet recorded."
                )
                recommendation = "Track subsequent running bill submissions for physical progress updates."

            findings_list.append(
                DelayFinding(
                    category=finding_category,
                    explanation=explanation,
                    daysElapsed=elapsed_days,
                    totalAllocatedDays=allocated_days,
                    scheduleProgressRatio=round(time_elapsed_ratio, 3),
                    observedMilestonePct=None,
                    slippageDaysEstimate=None,
                    contractorActiveWorkload=active_projects if has_contractor_record else None,
                    contractorPastDelayAvgDays=avg_delay_days if has_contractor_record else None,
                    verificationRecommendation=recommendation,
                )
            )

    # 7. Confidence Calibration
    if milestone_pct is not None and has_contractor_record:
        confidence = 0.88
        confidence_note = "High confidence: stipulated timeline, claimed milestone, and contractor capacity data available."
    elif milestone_pct is not None:
        confidence = 0.75
        confidence_note = "Moderate confidence: stipulated timeline and claimed milestone available; contractor workload unrecorded."
    else:
        confidence = 0.55
        confidence_note = "Restrained confidence: evaluated on calendar elapsed duration only; progress milestone not reported."

    observed_values: Dict[str, Any] = {
        "sanctionDate": str(sanction_date),
        "stipulatedCompletionDate": str(stipulated_completion),
        "evaluationDate": str(evaluation_date),
        "allocatedDays": allocated_days,
        "elapsedDays": elapsed_days,
        "remainingDays": remaining_days,
        "overdueDays": overdue_days,
        "timeElapsedRatio": round(time_elapsed_ratio, 4),
        "claimedMilestonePct": milestone_pct,
        "contractorActiveProjects": active_projects if has_contractor_record else None,
        "contractorAvgDelayDays": avg_delay_days if has_contractor_record else None,
        "contractorDefectNotices": defect_notices if has_contractor_record else None,
    }

    final_score = round(min(100.0, max(0.0, score)), 2)

    return DelayPredictionEngineResult(
        status="EVALUATED",
        score=final_score,
        confidence=confidence,
        confidenceNote=confidence_note,
        findingCategory=finding_category,
        explanation=explanation,
        observedValues=observed_values,
        comparisonBasis="Stipulated contract timeline vs elapsed calendar days, observed milestones, and contractor capacity.",
        humanVerificationRecommendation=recommendation,
        findings=findings_list,
        supportingEvidenceRefs=[],
        supportingProjectRefs=[],
        supportingRecordRefs=supporting_records,
    )
