from datetime import datetime, timezone
from typing import Dict, List, Tuple
from app.core.config import settings
from app.engines.cost_anomaly import evaluate_cost_anomaly
from app.engines.delay_prediction import evaluate_delay_risk
from app.engines.duplicate_detection import evaluate_duplicate_risk
from app.engines.progress_expenditure import evaluate_progress_spend_divergence
from app.engines.visual_evidence import evaluate_visual_evidence
from app.schemas.assessment import (
    AssessmentSummary,
    CrossEvidenceTriangulation,
    EngineResultsCollection,
    ExplainabilityReport,
    PrimaryRiskDriver,
    ProjectAssessmentRequest,
    ProjectAssessmentResponse,
    SuggestedFieldCheckpoint,
)


def compute_verification_priority_score(
    engine_results: EngineResultsCollection,
    critical_adjustments: float = 0.0,
) -> Tuple[float | None, str, float | None, str]:
    """Computes the Verification-Priority Score and Data Completeness Index
    following the approved mathematical specification in Section 3 of ARCHITECTURE_NOTES.md.

    Separates engine implementation availability (UNAVAILABLE) from evidence completeness
    (INSUFFICIENT_DATA vs EVALUATED).
    """
    weights = {
        "costAnomaly": settings.WEIGHT_COST_ANOMALY,
        "duplicateRisk": settings.WEIGHT_DUPLICATE_DETECTION,
        "delayRisk": settings.WEIGHT_DELAY_PREDICTION,
        "progressSpendDivergence": settings.WEIGHT_PROGRESS_EXPENDITURE,
        "visualEvidence": settings.WEIGHT_VISUAL_EVIDENCE,
    }

    results_dict = {
        "costAnomaly": engine_results.costAnomaly,
        "duplicateRisk": engine_results.duplicateRisk,
        "delayRisk": engine_results.delayRisk,
        "progressSpendDivergence": engine_results.progressSpendDivergence,
        "visualEvidence": engine_results.visualEvidence,
    }

    # A: Engines active/implemented to evaluate evidence (status is EVALUATED or INSUFFICIENT_DATA)
    # Excludes UNAVAILABLE (unimplemented) and FAILED (execution/infrastructure error).
    evaluable_engines = [
        name for name, res in results_dict.items()
        if res.status in ("EVALUATED", "INSUFFICIENT_DATA")
    ]

    # E: Engines that successfully evaluated with sufficient evidence
    evaluated_engines = [
        name for name, res in results_dict.items()
        if res.status == "EVALUATED" and res.score is not None
    ]

    # Case 1: When A is empty (all engines UNAVAILABLE, FAILED, or offline),
    # evidence completeness cannot be assessed. Return NOT_ASSESSED and null completeness.
    if not evaluable_engines:
        return (
            None,  # verificationPriorityScore is null
            "NOT_EVALUATED",
            None,  # dataCompletenessIndex is null
            "NOT_ASSESSED",
        )

    # Case 2: A is non-empty, but E is empty (all evaluable engines had INSUFFICIENT_DATA).
    if not evaluated_engines:
        return (
            None,  # verificationPriorityScore is null
            "NOT_EVALUATED",
            0.0,
            "INSUFFICIENT_EVIDENCE_FIELD_VERIFICATION_RECOMMENDED",
        )

    # Case 3: A is non-empty and E is non-empty.
    # C_data = sum(w_i for i in E) / sum(w_i for i in A)
    sum_evaluated_weights = sum(weights[name] for name in evaluated_engines)
    sum_evaluable_weights = sum(weights[name] for name in evaluable_engines)
    data_completeness_index = round(sum_evaluated_weights / sum_evaluable_weights, 4)

    completeness_status = (
        "COMPLETE_EVALUATION"
        if data_completeness_index >= 0.60
        else "INSUFFICIENT_EVIDENCE_FIELD_VERIFICATION_RECOMMENDED"
    )

    # At least one engine evaluated:
    weighted_sum = sum(weights[name] * results_dict[name].score for name in evaluated_engines)
    weight_total = sum(weights[name] for name in evaluated_engines)
    normalized_mean = weighted_sum / weight_total

    raw_score = normalized_mean + critical_adjustments
    final_score = round(min(100.0, max(0.0, raw_score)), 2)

    # Determine priority level based on final score
    if final_score < 30.0:
        priority_level = "LOW"
    elif final_score < 60.0:
        priority_level = "MODERATE"
    elif final_score < 80.0:
        priority_level = "HIGH"
    else:
        priority_level = "CRITICAL"

    return final_score, priority_level, data_completeness_index, completeness_status


def run_assessment(request: ProjectAssessmentRequest) -> ProjectAssessmentResponse:
    """Orchestrates Phase 1 assessment using the 5 stub verification engines."""
    # Execute individual engines (Engines 1, 2 & 3 implemented; Engines 4-5 stubs)
    cost_res = evaluate_cost_anomaly(request.costAnalysisItems, request.projectMaster, request.financials)
    dup_res = evaluate_duplicate_risk(request.projectMaster, request.duplicateCandidateProjects)
    delay_res = evaluate_delay_risk(request.timeline, request.reportedContractorRecord, request.financials)
    progress_res = evaluate_progress_spend_divergence(request.financials, request.costAnalysisItems)
    visual_res = evaluate_visual_evidence(
        photos=request.photoEvidence,
        project_master=request.projectMaster,
        financials=request.financials,
        timeline=request.timeline,
        historical_photos=getattr(request, "historicalPhotoRecords", []),
    )

    engine_collection = EngineResultsCollection(
        costAnomaly=cost_res,
        duplicateRisk=dup_res,
        delayRisk=delay_res,
        progressSpendDivergence=progress_res,
        visualEvidence=visual_res,
    )

    score, level, completeness_index, completeness_status = compute_verification_priority_score(
        engine_collection
    )

    now = datetime.now(timezone.utc)
    if completeness_status == "NOT_ASSESSED":
        disclaimer = (
            "Analytical verification engines are currently unavailable or unimplemented. "
            "VerificationPriorityScore and Data Completeness Index are not assessed (null); "
            "this does not indicate low risk or verified data completeness."
        )
    elif score is not None:
        disclaimer = (
            "Illustrative synthetic assessment. Verification priority recommendation only; "
            "not a finding of fraud or guilt."
        )
    else:
        disclaimer = (
            "No engines evaluated due to absence of verifiable records. VerificationPriorityScore is null "
            "('Not evaluated'); this does NOT indicate Low Risk."
        )

    # Preserve infrastructure/execution failure diagnostics
    failed_engines = [
        name for name, res in [
            ("costAnomaly", engine_collection.costAnomaly),
            ("duplicateRisk", engine_collection.duplicateRisk),
            ("delayRisk", engine_collection.delayRisk),
            ("progressSpendDivergence", engine_collection.progressSpendDivergence),
            ("visualEvidence", engine_collection.visualEvidence),
        ]
        if res.status == "FAILED"
    ]
    if failed_engines:
        disclaimer += (
            f" [DIAGNOSTIC: Execution failure in engine(s): {', '.join(failed_engines)}. "
            f"Excluded from evidence-completeness denominator; investigation recommended.]"
        )

    summary = AssessmentSummary(
        projectId=request.assessmentContext.projectId,
        verificationPriorityScore=score,
        priorityLevel=level,
        dataCompletenessIndex=completeness_index,
        completenessStatus=completeness_status,
        evaluatedAt=now,
        modelVersion=request.assessmentContext.modelVersion,
        disclaimer=disclaimer,
    )

    # Cross-evidence triangulation
    is_mb_sync = None
    if progress_res.status == "EVALUATED":
        prog_cat = getattr(progress_res, "findingCategory", None)
        if prog_cat in ("PROGRESS_SPEND_ALIGNED", "PROGRESS_LEADS_EXPENDITURE"):
            is_mb_sync = True
        elif prog_cat in ("EXPENDITURE_LEADS_PROGRESS", "MB_EXCEEDS_SANCTION", "EXPENDITURE_EXCEEDS_SANCTION"):
            is_mb_sync = False
        else:
            is_mb_sync = True

    is_visual_stage_consistent = None
    if visual_res.status == "EVALUATED" and getattr(visual_res, "findings", None):
        stage_findings = [
            f for f in visual_res.findings
            if getattr(f, "category", None) in ("STAGE_PROGRESS_ALIGNED", "REPORTED_STAGE_DEFICIT", "REPORTED_STAGE_LEADS_PROGRESS")
        ]
        if stage_findings:
            is_visual_stage_consistent = all(f.category == "STAGE_PROGRESS_ALIGNED" for f in stage_findings)

    is_geotag_within_tolerance = None
    if visual_res.status == "EVALUATED" and getattr(visual_res, "findings", None):
        geotag_findings = [f for f in visual_res.findings if getattr(f, "spatialDistanceMeters", None) is not None]
        if geotag_findings:
            is_geotag_within_tolerance = all(f.spatialDistanceMeters <= 100.0 for f in geotag_findings)

    cross_evidence = CrossEvidenceTriangulation(
        isMbExpenditureSynchronized=is_mb_sync,
        isVisualStageConsistent=is_visual_stage_consistent,
        isGeotagWithinTolerance=is_geotag_within_tolerance,
        duplicateSpatialFound=bool(dup_res.supportingProjectRefs),
    )

    # Explainability report: Dynamic drivers from implemented engines + scaffolding fallback
    primary_drivers: List[PrimaryRiskDriver] = []
    checkpoints: List[SuggestedFieldCheckpoint] = []

    if cost_res.status == "EVALUATED" and cost_res.score is not None:
        if getattr(cost_res, "findingCategory", None) in ("ELEVATED_UNIT_RATE", "COST_EXCEEDS_SANCTION") or cost_res.score >= 50.0:
            primary_drivers.append(
                PrimaryRiskDriver(
                    factor="Unit Rate Elevation",
                    impact=f"+{round(cost_res.score * settings.WEIGHT_COST_ANOMALY, 1)} pts",
                    description=getattr(cost_res, "explanation", None) or "Claimed rate deviates significantly above peer group baseline.",
                    supportingEvidenceRefs=cost_res.supportingEvidenceRefs,
                    supportingProjectRefs=[],
                    supportingRecordRefs=[],
                )
            )

    rec = getattr(cost_res, "humanVerificationRecommendation", None)
    if rec:
        checkpoints.append(
            SuggestedFieldCheckpoint(
                checkpoint=rec,
                targetEvidenceRef=cost_res.supportingEvidenceRefs[0] if cost_res.supportingEvidenceRefs else None,
            )
        )
    else:
        checkpoints.append(
            SuggestedFieldCheckpoint(
                checkpoint="Verify physical execution stage and measurement book folios against claimed bill.",
                targetEvidenceRef=cost_res.supportingEvidenceRefs[0] if cost_res.supportingEvidenceRefs else None,
            )
        )

    # Delay risk driver and checkpoint
    if delay_res.status == "EVALUATED" and delay_res.score is not None:
        if getattr(delay_res, "findingCategory", None) in ("CRITICAL_DELAY_OVERDUE", "SCHEDULE_SLIPPAGE_RISK") or delay_res.score >= 40.0:
            is_overdue = getattr(delay_res, "findingCategory", None) == "CRITICAL_DELAY_OVERDUE"
            factor_title = "Project Overdue Beyond Stipulated Date" if is_overdue else "Schedule Slippage / Milestone Lag"
            primary_drivers.append(
                PrimaryRiskDriver(
                    factor=factor_title,
                    impact=f"+{round(delay_res.score * settings.WEIGHT_DELAY_PREDICTION, 1)} pts",
                    description=getattr(delay_res, "explanation", None) or "Schedule analysis indicates critical milestone lag or overdue project status.",
                    supportingEvidenceRefs=delay_res.supportingEvidenceRefs,
                    supportingProjectRefs=[],
                    supportingRecordRefs=delay_res.supportingRecordRefs,
                )
            )

    delay_rec = getattr(delay_res, "humanVerificationRecommendation", None)
    if delay_rec and delay_rec not in [c.checkpoint for c in checkpoints]:
        checkpoints.append(
            SuggestedFieldCheckpoint(
                checkpoint=delay_rec,
                targetEvidenceRef=delay_res.supportingEvidenceRefs[0] if delay_res.supportingEvidenceRefs else None,
            )
        )

    # Progress-Expenditure risk driver and checkpoint
    if progress_res.status == "EVALUATED" and progress_res.score is not None:
        p_cat = getattr(progress_res, "findingCategory", None)
        if p_cat in ("EXPENDITURE_LEADS_PROGRESS", "MB_EXCEEDS_SANCTION", "EXPENDITURE_EXCEEDS_SANCTION", "BILL_EXCEEDS_MB") or progress_res.score >= 40.0:
            factor_title = "Progress-Expenditure Divergence"
            if p_cat == "MB_EXCEEDS_SANCTION":
                factor_title = "MB Measurement Outlay Exceeds Project Sanction"
            elif p_cat == "EXPENDITURE_LEADS_PROGRESS":
                factor_title = "Expenditure Disproportionately Leads Physical Progress"
            elif p_cat == "EXPENDITURE_EXCEEDS_SANCTION":
                factor_title = "Cumulative Expenditure Exceeds Sanctioned Budget"

            primary_drivers.append(
                PrimaryRiskDriver(
                    factor=factor_title,
                    impact=f"+{round(progress_res.score * settings.WEIGHT_PROGRESS_EXPENDITURE, 1)} pts",
                    description=getattr(progress_res, "explanation", None) or "Progress-expenditure analysis indicates material divergence between physical milestones and financial disbursements.",
                    supportingEvidenceRefs=progress_res.supportingEvidenceRefs,
                    supportingProjectRefs=[],
                    supportingRecordRefs=progress_res.supportingRecordRefs,
                )
            )

    prog_rec = getattr(progress_res, "humanVerificationRecommendation", None)
    if prog_rec and prog_rec not in [c.checkpoint for c in checkpoints]:
        checkpoints.append(
            SuggestedFieldCheckpoint(
                checkpoint=prog_rec,
                targetEvidenceRef=progress_res.supportingEvidenceRefs[0] if progress_res.supportingEvidenceRefs else None,
            )
        )

    # Duplicate risk driver and checkpoint
    if dup_res.status == "EVALUATED" and dup_res.score is not None:
        dup_cat = getattr(dup_res, "findingCategory", None)
        if dup_cat in ("POTENTIAL_DUPLICATE_SCOPE", "SPATIAL_CLUSTER_DIFFERENT_SCOPE", "SPATIAL_PROXIMITY_UNVERIFIED_SCOPE") or dup_res.score >= 40.0:
            factor_title = "Potential Duplicate Scope / Geographic Cluster"
            if dup_cat == "POTENTIAL_DUPLICATE_SCOPE":
                factor_title = "High Spatial Proximity and Textual Scope Overlap"
            elif dup_cat == "SPATIAL_CLUSTER_DIFFERENT_SCOPE":
                factor_title = "Spatial Proximity in Shared Cluster (Different Category)"
            elif dup_cat == "SPATIAL_PROXIMITY_UNVERIFIED_SCOPE":
                factor_title = "Spatial Proximity with Unverified Scope Descriptions"
            elif dup_cat == "TEXTUAL_SIMILARITY_UNVERIFIED_LOCATION":
                factor_title = "Textual Scope Similarity with Unverified Geographic Coordinates"
            elif dup_cat == "TEXTUAL_SIMILARITY_DISPERSED":
                factor_title = "Textual Scope Similarity in Dispersed Location"

            primary_drivers.append(
                PrimaryRiskDriver(
                    factor=factor_title,
                    impact=f"+{round(dup_res.score * settings.WEIGHT_DUPLICATE_DETECTION, 1)} pts",
                    description=getattr(dup_res, "explanation", None) or "Geographic and scope comparison indicates proximity to previously sanctioned works.",
                    supportingEvidenceRefs=dup_res.supportingEvidenceRefs,
                    supportingProjectRefs=dup_res.supportingProjectRefs,
                    supportingRecordRefs=[],
                )
            )

    dup_rec = getattr(dup_res, "humanVerificationRecommendation", None)
    if dup_rec and dup_rec not in [c.checkpoint for c in checkpoints]:
        checkpoints.append(
            SuggestedFieldCheckpoint(
                checkpoint=dup_rec,
                targetEvidenceRef=dup_res.supportingEvidenceRefs[0] if dup_res.supportingEvidenceRefs else None,
            )
        )

    # Visual evidence risk driver and checkpoint
    if visual_res.status == "EVALUATED" and visual_res.score is not None:
        vis_cat = getattr(visual_res, "findingCategory", None)
        if vis_cat in ("REPORTED_STAGE_DEFICIT", "GEOTAG_OUT_OF_TOLERANCE", "POTENTIAL_IMAGE_REUSE_CANDIDATE", "FUTURE_TIMESTAMP_ANOMALY") or visual_res.score >= 40.0:
            factor_title = "Photo Metadata / Reported Stage Discrepancy"
            if vis_cat == "REPORTED_STAGE_DEFICIT":
                factor_title = "Reported Construction Stage Deficit vs. Milestone Progress"
            elif vis_cat == "GEOTAG_OUT_OF_TOLERANCE":
                factor_title = "Photo Geotag Location Beyond Site Tolerance (>500m)"
            elif vis_cat == "POTENTIAL_IMAGE_REUSE_CANDIDATE":
                factor_title = "Potential Photo Reuse / Duplicate Perceptual Hash Match"
            elif vis_cat == "FUTURE_TIMESTAMP_ANOMALY":
                factor_title = "Photo Capture Timestamp Beyond Evaluation Date"

            primary_drivers.append(
                PrimaryRiskDriver(
                    factor=factor_title,
                    impact=f"+{round(visual_res.score * settings.WEIGHT_VISUAL_EVIDENCE, 1)} pts",
                    description=getattr(visual_res, "explanation", None) or "Visual evidence analysis identified discrepancies in reported stage or photo metadata.",
                    supportingEvidenceRefs=visual_res.supportingEvidenceRefs,
                    supportingProjectRefs=visual_res.supportingProjectRefs,
                    supportingRecordRefs=[],
                )
            )

    vis_rec = getattr(visual_res, "humanVerificationRecommendation", None)
    if vis_rec and vis_rec not in [c.checkpoint for c in checkpoints]:
        checkpoints.append(
            SuggestedFieldCheckpoint(
                checkpoint=vis_rec,
                targetEvidenceRef=visual_res.supportingEvidenceRefs[0] if visual_res.supportingEvidenceRefs else None,
            )
        )

    if score is not None and not primary_drivers:
        primary_drivers.append(
            PrimaryRiskDriver(
                factor="Initial Scaffolding Baseline",
                impact="0.0 pts",
                description="Scaffolding execution: Baseline stub engines active pending Phase 2 models.",
                supportingEvidenceRefs=[],
                supportingProjectRefs=[],
                supportingRecordRefs=[],
            )
        )

    explainability = ExplainabilityReport(
        primaryRiskDrivers=primary_drivers,
        suggestedFieldCheckpoints=checkpoints,
    )

    return ProjectAssessmentResponse(
        assessmentSummary=summary,
        engineResults=engine_collection,
        crossEvidenceTriangulation=cross_evidence,
        explainability=explainability,
    )
