import math
from typing import Dict, List, Optional, Tuple
from app.schemas.agentic import (
    InspectorAssistanceOutput,
    InspectorAssistanceRequest,
    PolicyEvaluationOutput,
    PolicyEvaluationRequest,
    SlaPredictionOutput,
    SlaPredictionRequest,
)

_SENSITIVE_TERMS = {
    "bribe", "corruption", "fraud", "kickback", "threat", "harassment", "violence",
    "collapse", "fatal", "death", "minor", "child", "caste", "discrimination",
    "रिश्वत", "भ्रष्टाचार", "धमकी", "लाच", "फसवणूक", "अपघात",
}


def _haversine_meters(lat1: float, lon1: float, lat2: float, lon2: float) -> float:
    r = 6371000.0
    p1, p2 = math.radians(lat1), math.radians(lat2)
    dp = math.radians(lat2 - lat1)
    dl = math.radians(lon2 - lon1)
    a = math.sin(dp / 2) ** 2 + math.cos(p1) * math.cos(p2) * math.sin(dl / 2) ** 2
    return 2 * r * math.atan2(math.sqrt(a), math.sqrt(1 - a))


def evaluate_policy_gate(req: PolicyEvaluationRequest) -> PolicyEvaluationOutput:
    lower = req.text.lower()
    sensitive = any(term in lower for term in _SENSITIVE_TERMS)

    if req.confidence >= req.highConfidenceThreshold:
        band = "HIGH"
    elif req.confidence >= req.mediumConfidenceThreshold:
        band = "MEDIUM"
    else:
        band = "LOW"

    if sensitive:
        return PolicyEvaluationOutput(
            sensitiveCase=True,
            identityProtected=True,
            confidenceBand=band,
            outcome="MANDATORY_HUMAN_REVIEW",
            humanReviewRequired=True,
            autoClosePermitted=False,
            autoRejectPermitted=False,
            policyReason="Sensitive policy trigger detected: automatic closure is blocked and mandatory human officer review is required.",
        )

    if band == "LOW":
        return PolicyEvaluationOutput(
            sensitiveCase=False,
            identityProtected=True,
            confidenceBand=band,
            outcome="MANDATORY_HUMAN_REVIEW",
            humanReviewRequired=True,
            autoClosePermitted=False,
            autoRejectPermitted=False,
            policyReason=f"Confidence ({req.confidence:.2f}) is below threshold ({req.mediumConfidenceThreshold:.2f}); routed to mandatory human review.",
        )

    if band == "MEDIUM":
        return PolicyEvaluationOutput(
            sensitiveCase=False,
            identityProtected=True,
            confidenceBand=band,
            outcome="REVIEWER_CONFIRMATION",
            humanReviewRequired=True,
            autoClosePermitted=False,
            autoRejectPermitted=False,
            policyReason="Medium confidence: requires authorized District Reviewer confirmation before status progression.",
        )

    return PolicyEvaluationOutput(
        sensitiveCase=False,
        identityProtected=True,
        confidenceBand=band,
        outcome="ROUTINE_ELIGIBLE",
        humanReviewRequired=False,
        autoClosePermitted=False,
        autoRejectPermitted=False,
        policyReason="High-confidence non-sensitive intake eligible for routine routing to jurisdiction queue (auto-rejection and sanction approval remain prohibited).",
    )


def compute_grievance_priority(
    urgency: str,
    estimated_people: Optional[int],
    sensitive: bool,
    duplicate_count: int,
) -> Tuple[float, List[str]]:
    score = 20.0
    factors: List[str] = ["Base civic intake weight: 20.0"]

    if urgency == "HIGH":
        score += 35.0
        factors.append("High urgency / public safety indicator: +35.0")
    elif urgency == "MEDIUM":
        score += 15.0
        factors.append("Moderate urgency indicator: +15.0")

    if estimated_people is not None and estimated_people > 0:
        pop_pts = min(25.0, math.log10(max(1, estimated_people)) * 8.0)
        score += pop_pts
        factors.append(f"Citizen-reported affected population ({estimated_people}): +{pop_pts:.1f}")

    if sensitive:
        score += 15.0
        factors.append("Sensitive policy flag (human review priority): +15.0")

    if duplicate_count > 1:
        rec_pts = min(10.0, duplicate_count * 2.5)
        score += rec_pts
        factors.append(f"Recurrence across {duplicate_count} records (capped): +{rec_pts:.1f}")

    return round(min(100.0, score), 2), factors


def run_verification_assistant(req: InspectorAssistanceRequest) -> InspectorAssistanceOutput:
    gap = abs(req.reportedProgressPct - req.observedProgressPct)
    stage_mismatch = bool(req.claimedStage and req.claimedStage.upper() != req.observedStage.upper())

    missing: List[str] = []
    if req.photoCount == 0:
        missing.append("At least one on-site construction photograph is required.")
    if not req.hasExif or req.photoLatitude is None or req.photoLongitude is None:
        missing.append("EXIF GPS metadata unavailable on submitted photograph.")
    if not req.approvedDescription:
        missing.append("Approved sanction work description missing for scope comparison.")

    dist_m: Optional[float] = None
    geo_mismatch = False
    if (
        req.siteLatitude is not None
        and req.siteLongitude is not None
        and req.photoLatitude is not None
        and req.photoLongitude is not None
    ):
        dist_m = _haversine_meters(req.siteLatitude, req.siteLongitude, req.photoLatitude, req.photoLongitude)
        if dist_m > 500.0:
            geo_mismatch = True

    discrepancy = gap > 20.0 or stage_mismatch or geo_mismatch or req.isDuplicatePhotoHash
    if gap > 35.0 or geo_mismatch or req.isDuplicatePhotoHash:
        severity = "HIGH"
    elif discrepancy:
        severity = "MODERATE"
    else:
        severity = "NONE"

    distinction: Dict[str, str] = {
        "verifiedMetadata": (
            f"Photo GPS offset {dist_m:.1f}m from sanctioned coordinate."
            if dist_m is not None
            else "No verified site-to-photo GPS offset available."
        ),
        "extractedMetadata": "EXIF GPS/timestamp extracted" if req.hasExif else "EXIF metadata unavailable",
        "inferredInformation": f"Observed vs reported progress delta: {gap:.1f}% (AI discrepancy severity: {severity}).",
        "missingOrUncertain": "; ".join(missing) if missing else "None",
    }

    summary = (
        f"Inspection summary for {req.workCode} ({req.projectTitle}): "
        f"Reported {req.reportedProgressPct:.0f}% vs Observed {req.observedProgressPct:.0f}% at stage {req.observedStage}."
    )

    return InspectorAssistanceOutput(
        inspectionSummary=summary,
        claimedVsObservedDiscrepancy=discrepancy,
        discrepancySeverity=severity,
        missingEvidenceChecklist=missing,
        metadataDistinction=distinction,
        reviewerEscalationRecommended=(severity == "HIGH"),
        disclaimer="AI inspection summary highlights potential discrepancies for human review. It is not independent completion proof.",
    )


def run_sla_prediction(req: SlaPredictionRequest) -> SlaPredictionOutput:
    remaining = round(req.slaDeadlineHours - req.ageHours, 2)
    if req.historicalSampleCount < 3 and req.ageHours <= 0:
        return SlaPredictionOutput(
            referenceId=req.referenceId,
            remainingHours=remaining,
            delayRisk="UNAVAILABLE",
            confidence=None,
            explanation="Insufficient historical duration data and zero elapsed age for SLA prediction.",
        )

    ratio = req.ageHours / max(1.0, req.slaDeadlineHours)
    backlog_factor = min(0.25, req.departmentPendingCount * 0.02)
    risk_score = ratio + backlog_factor

    if remaining <= 0 or risk_score >= 0.90:
        risk = "HIGH"
        bottleneck = "Approaching or exceeding configured SLA deadline under current department queue."
        escalation = "Escalate to District Reviewer / District Authority supervisor."
    elif risk_score >= 0.65:
        risk = "MEDIUM"
        bottleneck = "Moderate queue workload may delay resolution past target window."
        escalation = "Send early SLA warning to assigned reviewer."
    else:
        risk = "LOW"
        bottleneck = None
        escalation = None

    conf = 0.78 if req.historicalSampleCount >= 10 else 0.45
    return SlaPredictionOutput(
        referenceId=req.referenceId,
        remainingHours=remaining,
        delayRisk=risk,
        predictedBottleneck=bottleneck,
        recommendedEscalation=escalation,
        confidence=conf,
        explanation=(
            f"Elapsed {req.ageHours:.1f}h of {req.slaDeadlineHours:.1f}h SLA ({req.departmentPendingCount} pending in queue). "
            + ("Low confidence due to limited historical samples." if conf < 0.6 else "Supported by historical resolution baseline.")
        ),
    )
