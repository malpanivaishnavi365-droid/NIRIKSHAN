import difflib
import math
import re
from typing import Any, Dict, List, Optional, Set, Tuple, Union

from app.schemas.assessment import (
    Coordinates,
    DuplicateCandidateProjectInput,
    DuplicateDetectionEngineResult,
    DuplicateMatchFinding,
    EngineResult,
    ProjectMasterInput,
    ProximityThresholds,
)

# Administrative stopwords to filter out generic municipal/government tender terminology
ADMIN_STOPWORDS: Set[str] = {
    "construction",
    "of",
    "and",
    "in",
    "from",
    "to",
    "at",
    "for",
    "near",
    "with",
    "the",
    "a",
    "an",
    "by",
    "on",
    "as",
    "side",
    "village",
    "ward",
    "dist",
    "district",
    "block",
    "nagar",
    "gram",
}

EARTH_RADIUS_METERS = 6371000.0


def _is_finite_number(val: Any) -> bool:
    """Returns True only if val is a finite int or float (excluding bools, NaN, Inf)."""
    return (
        isinstance(val, (int, float))
        and not isinstance(val, bool)
        and math.isfinite(val)
    )


def _validate_coordinates(coords: Optional[Coordinates]) -> Optional[Tuple[float, float]]:
    """Validates and extracts (latitude, longitude) as finite floats in valid WGS-84 range.

    Latitude must be in [-90.0, 90.0] and Longitude in [-180.0, 180.0].
    """
    if coords is None:
        return None

    lat = getattr(coords, "latitude", None)
    lon = getattr(coords, "longitude", None)

    if not _is_finite_number(lat) or not _is_finite_number(lon):
        return None

    lat_f = float(lat)
    lon_f = float(lon)

    if not (-90.0 <= lat_f <= 90.0 and -180.0 <= lon_f <= 180.0):
        return None

    return lat_f, lon_f


def _calculate_haversine_distance(
    lat1: float,
    lon1: float,
    lat2: float,
    lon2: float,
) -> float:
    """Calculates great-circle geodesic distance in meters using the Haversine formula."""
    phi1 = math.radians(lat1)
    phi2 = math.radians(lat2)
    dphi = math.radians(lat2 - lat1)
    dlam = math.radians(lon2 - lon1)

    a = (
        math.sin(dphi / 2.0) ** 2
        + math.cos(phi1) * math.cos(phi2) * (math.sin(dlam / 2.0) ** 2)
    )
    # Defensively clamp to [0.0, 1.0] to prevent math domain error due to floating precision
    a_clamped = min(1.0, max(0.0, a))
    c = 2.0 * math.atan2(math.sqrt(a_clamped), math.sqrt(1.0 - a_clamped))
    return EARTH_RADIUS_METERS * c


def _calculate_spatial_score(
    distance_meters: Optional[float],
    thresholds: Optional[ProximityThresholds],
) -> Tuple[float, str]:
    """Computes bounded spatial proximity risk score (0.0 to 100.0) and proximity band.

    Bands:
      - STRICT_POINT (<= strictPoint): 90.0 to 100.0 pts
      - CLUSTER_BUFFER (strictPoint to clusterBuffer): 60.0 to 89.0 pts
      - NEIGHBORHOOD_BUFFER (clusterBuffer to neighborhoodBuffer): 20.0 to 59.0 pts
      - OUT_OF_PROXIMITY (> neighborhoodBuffer): 0.0 pts
      - UNKNOWN_COORDINATES: 0.0 pts
    """
    if distance_meters is None or not _is_finite_number(distance_meters) or distance_meters < 0:
        return 0.0, "UNKNOWN_COORDINATES"

    strict = 50.0
    cluster = 100.0
    neigh = 250.0

    if thresholds:
        t_strict = getattr(thresholds, "strictPoint", None)
        t_cluster = getattr(thresholds, "clusterBuffer", None)
        t_neigh = getattr(thresholds, "neighborhoodBuffer", None)
        if _is_finite_number(t_strict) and t_strict > 0:
            strict = float(t_strict)
        if _is_finite_number(t_cluster) and t_cluster > strict:
            cluster = float(t_cluster)
        if _is_finite_number(t_neigh) and t_neigh > cluster:
            neigh = float(t_neigh)

    d = float(distance_meters)
    if d <= strict:
        score = 100.0 - (d / strict) * 10.0
        return round(max(90.0, min(100.0, score)), 2), "STRICT_POINT"
    elif d <= cluster:
        score = 60.0 + ((cluster - d) / (cluster - strict)) * 29.0
        return round(max(60.0, min(89.0, score)), 2), "CLUSTER_BUFFER"
    elif d <= neigh:
        score = 20.0 + ((neigh - d) / (neigh - cluster)) * 39.0
        return round(max(20.0, min(59.0, score)), 2), "NEIGHBORHOOD_BUFFER"
    else:
        return 0.0, "OUT_OF_PROXIMITY"


def _tokenize(text: Optional[str]) -> List[str]:
    """Normalizes text into clean lowercase alphanumeric tokens filtered of administrative stopwords."""
    if not text:
        return []
    clean = re.sub(r"[^a-zA-Z0-9\s]", " ", str(text).lower())
    words = clean.split()
    meaningful = [w for w in words if w not in ADMIN_STOPWORDS and len(w) > 1]
    # Fallback to all words if all tokens were stopwords
    return meaningful if meaningful else words


def _is_text_meaningful(title: Optional[str], desc: Optional[str] = None) -> bool:
    """Returns True only if title (or combined title + description) possesses meaningful

    non-empty lexical tokens beyond generic placeholders, punctuation, or single characters.
    """
    if not title:
        return False
    raw = str(title).strip().lower()
    if raw in ("", "-", "--", "n/a", "na", "nil", "none", "null", "undefined", "."):
        # Check if description can provide sufficient lexical scope
        if desc:
            raw_d = str(desc).strip().lower()
            if raw_d not in ("", "-", "--", "n/a", "na", "nil", "none", "null", "undefined", "."):
                d_tokens = _tokenize(raw_d)
                return len(d_tokens) >= 1 and len("".join(d_tokens)) >= 3
        return False
    tokens = _tokenize(raw)
    if not tokens:
        return False
    return len("".join(tokens)) >= 3


def _calculate_text_similarity(
    title1: str,
    desc1: Optional[str],
    title2: str,
    desc2: Optional[str],
) -> float:
    """Calculates deterministic composite lexical similarity (0.0 to 1.0) using Jaccard,

    Containment, and SequenceMatcher.
    """
    toks1 = _tokenize(title1)
    toks2 = _tokenize(title2)

    if not toks1 or not toks2:
        return 0.0

    set1, set2 = set(toks1), set(toks2)
    intersection = len(set1 & set2)
    union = len(set1 | set2)

    jaccard = (intersection / union) if union > 0 else 0.0
    containment = (intersection / min(len(set1), len(set2))) if min(len(set1), len(set2)) > 0 else 0.0

    if intersection == 0:
        raw_seq = difflib.SequenceMatcher(None, " ".join(toks1), " ".join(toks2)).ratio()
        if raw_seq >= 0.75:
            composite_title = 0.30 * raw_seq
        else:
            composite_title = 0.0
    else:
        seq_ratio = difflib.SequenceMatcher(None, " ".join(toks1), " ".join(toks2)).ratio()
        composite_title = 0.40 * jaccard + 0.30 * containment + 0.30 * seq_ratio

    # If descriptions are also provided, blend them lightly
    if desc1 and desc2:
        d_toks1 = _tokenize(desc1)
        d_toks2 = _tokenize(desc2)
        if d_toks1 and d_toks2:
            d_s1, d_s2 = set(d_toks1), set(d_toks2)
            d_inter = len(d_s1 & d_s2)
            d_union = len(d_s1 | d_s2)
            d_jac = (d_inter / d_union) if d_union > 0 else 0.0
            d_seq = difflib.SequenceMatcher(None, " ".join(d_toks1), " ".join(d_toks2)).ratio()
            desc_sim = 0.50 * d_jac + 0.50 * d_seq
            composite = 0.75 * composite_title + 0.25 * desc_sim
            return round(max(0.0, min(1.0, composite)), 4)

    return round(max(0.0, min(1.0, composite_title)), 4)


def evaluate_duplicate_risk(
    project_master: ProjectMasterInput,
    candidates: List[DuplicateCandidateProjectInput],
) -> Union[DuplicateDetectionEngineResult, EngineResult]:
    """Engine 4: NLP + GIS Duplicate Project Detection Engine.

    Evaluates potential scope and geographic duplication against previously sanctioned
    or contemporaneous projects using deterministic spatial geodesics and lexical similarity.
    Explicitly distinguishes missing/unavailable comparison signals from evaluated zero scores.
    """
    if not candidates:
        return EngineResult(
            status="INSUFFICIENT_DATA",
            score=None,
            confidence=None,
            limitations="No duplicate candidate projects provided for screening.",
            supportingEvidenceRefs=[],
            supportingProjectRefs=[],
            supportingRecordRefs=[],
        )

    pm_coords = _validate_coordinates(project_master.coordinates)
    target_has_text = _is_text_meaningful(project_master.title, project_master.description)
    thresholds = getattr(project_master, "proximityThresholdsMeters", None)
    neigh_limit = 250.0
    if thresholds and _is_finite_number(getattr(thresholds, "neighborhoodBuffer", None)):
        neigh_limit = float(thresholds.neighborhoodBuffer)

    findings: List[DuplicateMatchFinding] = []
    screened_evidence_refs: List[str] = []
    proximate_project_refs: List[str] = []

    for cand in candidates:
        cand_coords = _validate_coordinates(cand.coordinates)
        cand_has_text = _is_text_meaningful(cand.title, cand.description)

        has_spatial_signal = (pm_coords is not None and cand_coords is not None)
        has_text_signal = (target_has_text and cand_has_text)

        # Distance computation
        distance_meters: Optional[float] = None
        if has_spatial_signal:
            distance_meters = round(
                _calculate_haversine_distance(
                    pm_coords[0],
                    pm_coords[1],
                    cand_coords[0],
                    cand_coords[1],
                ),
                2,
            )

        spatial_score, spatial_band = _calculate_spatial_score(distance_meters, thresholds)
        dist_display = f"{distance_meters}m" if distance_meters is not None else "unknown distance"

        # Work category gating
        cand_cat = str(cand.workCategory or "").strip().upper()
        pm_cat = str(project_master.workCategory or "").strip().upper()
        category_match = bool(cand_cat and pm_cat and cand_cat == pm_cat)

        # -------------------------------------------------------------------
        # Case A: Neither signal available (both spatial & text unavailable)
        # -------------------------------------------------------------------
        if not has_spatial_signal and not has_text_signal:
            finding = DuplicateMatchFinding(
                candidateProjectId=cand.candidateProjectId,
                workCode=cand.workCode,
                candidateTitle=cand.title or "",
                candidateCategory=cand.workCategory or "",
                spatialDistanceMeters=None,
                spatialProximityBand="UNKNOWN_COORDINATES",
                textualSimilarityScore=None,
                categoryMatch=category_match,
                matchCategory="INSUFFICIENT_COMPARISON_DATA",
                matchRiskScore=None,
                explanation=(
                    f"Candidate project '{cand.workCode}' lacks both valid geographic coordinates and meaningful "
                    f"scope descriptions; comparison cannot be evaluated."
                ),
                humanVerificationRecommendation=(
                    "Capture verified GPS coordinates and physical scope documentation during field verification."
                ),
            )
            findings.append(finding)
            continue

        # -------------------------------------------------------------------
        # Case B: Spatial-only comparison (valid coordinates, text unavailable)
        # -------------------------------------------------------------------
        if has_spatial_signal and not has_text_signal:
            # Conservative spatial-only score
            cand_score = min(50.0, spatial_score * 0.50) if spatial_score > 0.0 else 0.0

            if spatial_score >= 60.0:
                match_category = "SPATIAL_PROXIMITY_UNVERIFIED_SCOPE"
                explanation = (
                    f"Candidate project '{cand.workCode}' is located in geographic proximity ({dist_display}, {spatial_band}), "
                    f"but textual scope descriptions are unavailable for comparison. Nearby points do not establish duplicate or different construction scope."
                )
                recommendation = (
                    f"Conduct physical field boundary inspection to determine construction scope and verify non-duplication against candidate asset {cand.workCode}."
                )
            elif spatial_band == "NEIGHBORHOOD_BUFFER":
                match_category = "SPATIAL_PROXIMITY_UNVERIFIED_SCOPE"
                explanation = (
                    f"Candidate project '{cand.workCode}' is located in neighborhood proximity ({dist_display}), "
                    f"but textual scope descriptions are unavailable. Point proximity alone cannot determine scope overlap."
                )
                recommendation = "Verify site boundaries and physical asset locations during field inspection."
            else:
                match_category = "DISTANT_WORKS_UNVERIFIED_SCOPE"
                explanation = (
                    f"Candidate project '{cand.workCode}' is geographically dispersed ({dist_display}, {spatial_band}) "
                    f"with unavailable textual descriptions."
                )
                recommendation = "Routine field verification."

            finding = DuplicateMatchFinding(
                candidateProjectId=cand.candidateProjectId,
                workCode=cand.workCode,
                candidateTitle=cand.title or "",
                candidateCategory=cand.workCategory or "",
                spatialDistanceMeters=distance_meters,
                spatialProximityBand=spatial_band,
                textualSimilarityScore=None,  # Explicitly None (not 0.0)
                categoryMatch=category_match,
                matchCategory=match_category,
                matchRiskScore=round(float(cand_score), 2),
                explanation=explanation,
                humanVerificationRecommendation=recommendation,
            )
            findings.append(finding)

            if distance_meters is not None and distance_meters <= neigh_limit:
                if cand.candidateProjectId not in proximate_project_refs:
                    proximate_project_refs.append(cand.candidateProjectId)

            for ref in cand.evidenceRefs:
                if ref and ref not in screened_evidence_refs:
                    screened_evidence_refs.append(ref)
            continue

        # -------------------------------------------------------------------
        # Case C: Text-only comparison (valid text, coordinates unavailable)
        # -------------------------------------------------------------------
        if not has_spatial_signal and has_text_signal:
            text_sim = _calculate_text_similarity(
                project_master.title,
                project_master.description,
                cand.title,
                cand.description,
            )

            if text_sim >= 0.50:
                cand_score = min(40.0, text_sim * 100.0 * 0.50)
                match_category = "TEXTUAL_SIMILARITY_UNVERIFIED_LOCATION"
                explanation = (
                    f"Candidate project '{cand.workCode}' shares substantial scope keywords (similarity: {round(text_sim * 100, 1)}%), "
                    f"but geographic coordinates are unavailable for spatial corroboration. Textual similarity alone does not establish duplicate works."
                )
                recommendation = "Capture exact geo-coordinates during field verification to determine spatial proximity."
            else:
                cand_score = 0.0
                match_category = "DISTINCT_WORKS"
                explanation = (
                    f"Candidate project '{cand.workCode}' exhibits low keyword overlap ({round(text_sim * 100, 1)}%) with missing coordinates."
                )
                recommendation = "Capture GPS coordinates during field inspection."

            finding = DuplicateMatchFinding(
                candidateProjectId=cand.candidateProjectId,
                workCode=cand.workCode,
                candidateTitle=cand.title or "",
                candidateCategory=cand.workCategory or "",
                spatialDistanceMeters=None,  # Explicitly None (not 0.0)
                spatialProximityBand="UNKNOWN_COORDINATES",
                textualSimilarityScore=text_sim,
                categoryMatch=category_match,
                matchCategory=match_category,
                matchRiskScore=round(float(cand_score), 2),
                explanation=explanation,
                humanVerificationRecommendation=recommendation,
            )
            findings.append(finding)

            for ref in cand.evidenceRefs:
                if ref and ref not in screened_evidence_refs:
                    screened_evidence_refs.append(ref)
            continue

        # -------------------------------------------------------------------
        # Case D: Both signals available (valid coordinates & valid text)
        # -------------------------------------------------------------------
        text_sim = _calculate_text_similarity(
            project_master.title,
            project_master.description,
            cand.title,
            cand.description,
        )

        if not category_match:
            # Distinct work categories: suppress combined risk
            cand_score = min(20.0, spatial_score * 0.20)
            if spatial_score >= 60.0:
                match_category = "SPATIAL_CLUSTER_DIFFERENT_SCOPE"
                explanation = (
                    f"Candidate project '{cand.workCode}' is located in geographic proximity ({dist_display}, band: {spatial_band}), "
                    f"but operates under distinct work category ('{cand.workCategory}' vs '{project_master.workCategory}'). Minimal scope overlap expected."
                )
            else:
                match_category = "DISTINCT_WORKS"
                explanation = (
                    f"Candidate project '{cand.workCode}' represents distinct work category ('{cand.workCategory}' vs '{project_master.workCategory}') "
                    f"with distance {dist_display}."
                )
            recommendation = "Standard field verification; verify facility assets remain separate on site."
        else:
            # Same work category
            if spatial_score >= 60.0 and text_sim >= 0.35:
                # Strong spatial proximity and substantial textual overlap
                cand_score = min(100.0, 0.50 * spatial_score + 0.40 * (text_sim * 100.0) + 10.0)
                match_category = "POTENTIAL_DUPLICATE_SCOPE"
                explanation = (
                    f"Candidate project '{cand.workCode}' ({cand.title}) demonstrates high spatial proximity "
                    f"({dist_display}, {spatial_band}) and significant textual scope similarity "
                    f"({round(text_sim * 100, 1)}%) in category '{project_master.workCategory}'."
                )
                recommendation = (
                    f"Conduct physical boundary inspection to verify non-duplication of works against "
                    f"previously sanctioned asset {cand.workCode} ({cand.title})."
                )
            elif spatial_score >= 60.0:
                # Close spatial proximity, but genuinely dissimilar scope
                cand_score = min(100.0, 0.60 * spatial_score + 0.40 * (text_sim * 100.0))
                match_category = "SPATIAL_CLUSTER_DIFFERENT_SCOPE"
                explanation = (
                    f"Candidate project '{cand.workCode}' is in close spatial proximity ({dist_display}), "
                    f"but scope descriptions indicate distinct works within the same category."
                )
                recommendation = "Inspect physical boundaries to confirm separate physical execution from candidate project."
            elif spatial_band == "OUT_OF_PROXIMITY" and text_sim >= 0.50:
                cand_score = min(50.0, 0.80 * (text_sim * 100.0) * 0.50)
                match_category = "TEXTUAL_SIMILARITY_DISPERSED"
                explanation = (
                    f"Candidate project '{cand.workCode}' shares textual phrasing ({round(text_sim * 100, 1)}%), "
                    f"but is geographically dispersed ({dist_display}, outside neighborhood buffer)."
                )
                recommendation = "Standard field verification; check whether standard nomenclature accounts for title similarity."
            else:
                cand_score = min(100.0, 0.60 * spatial_score + 0.40 * (text_sim * 100.0))
                match_category = "DISTINCT_WORKS"
                explanation = (
                    f"Candidate project '{cand.workCode}' shows distinct physical scope and location ({dist_display})."
                )
                recommendation = "Routine physical verification."

        finding = DuplicateMatchFinding(
            candidateProjectId=cand.candidateProjectId,
            workCode=cand.workCode,
            candidateTitle=cand.title or "",
            candidateCategory=cand.workCategory or "",
            spatialDistanceMeters=distance_meters,
            spatialProximityBand=spatial_band,
            textualSimilarityScore=text_sim,
            categoryMatch=category_match,
            matchCategory=match_category,
            matchRiskScore=round(float(cand_score), 2),
            explanation=explanation,
            humanVerificationRecommendation=recommendation,
        )
        findings.append(finding)

        if distance_meters is not None and distance_meters <= neigh_limit:
            if cand.candidateProjectId not in proximate_project_refs:
                proximate_project_refs.append(cand.candidateProjectId)

        for ref in cand.evidenceRefs:
            if ref and ref not in screened_evidence_refs:
                screened_evidence_refs.append(ref)

    # -----------------------------------------------------------------------
    # 5. Project-level aggregation & confidence calibration
    # -----------------------------------------------------------------------
    limitations = (
        "Assessment based on Euclidean/Haversine point-proximity and deterministic n-gram lexical similarity. "
        "Point proximity does not establish linear or polygon footprint overlap; field boundary inspection is required."
    )

    usable_findings = [
        f for f in findings
        if f.matchRiskScore is not None and f.matchCategory != "INSUFFICIENT_COMPARISON_DATA"
    ]

    # If all candidates lacked sufficient data for comparison:
    if not usable_findings:
        return DuplicateDetectionEngineResult(
            status="INSUFFICIENT_DATA",
            score=None,
            confidence=None,
            confidenceNote="Insufficient comparison data; candidate works lack usable geographic coordinates and/or scope descriptions.",
            limitations=limitations,
            supportingEvidenceRefs=screened_evidence_refs,
            supportingProjectRefs=[],
            supportingRecordRefs=[],
            findingCategory="INSUFFICIENT_DATA",
            explanation=f"Screened {len(findings)} candidate project(s), but none possessed sufficient coordinates or text for evaluation.",
            screenedCandidatesCount=len(findings),
            highestRiskScore=None,
            closestDistanceMeters=None,
            observedValues={
                "screenedCandidatesCount": len(findings),
                "usableCandidatesCount": 0,
                "highestMatchRiskScore": None,
                "closestDistanceMeters": None,
            },
            comparisonBasis="Insufficient comparison data across screened candidates.",
            humanVerificationRecommendation="Capture GPS coordinates and detailed scope descriptions during field verification.",
            findings=findings,
        )

    # Usable candidate aggregation
    highest_finding = max(usable_findings, key=lambda f: f.matchRiskScore or 0.0)
    highest_risk_score = round(float(highest_finding.matchRiskScore), 2)

    valid_distances = [f.spatialDistanceMeters for f in usable_findings if f.spatialDistanceMeters is not None]
    closest_distance = min(valid_distances) if valid_distances else None

    # Overall finding category determination
    usable_categories = {f.matchCategory for f in usable_findings}
    if "POTENTIAL_DUPLICATE_SCOPE" in usable_categories:
        overall_category = "POTENTIAL_DUPLICATE_SCOPE"
        overall_explanation = (
            f"Screened {len(findings)} candidate project(s). Detected potential duplicate scope with "
            f"candidate '{highest_finding.workCode}' (risk score: {highest_risk_score}, distance: {highest_finding.spatialDistanceMeters}m)."
        )
        overall_rec = highest_finding.humanVerificationRecommendation
    elif "SPATIAL_CLUSTER_DIFFERENT_SCOPE" in usable_categories:
        overall_category = "SPATIAL_CLUSTER_DIFFERENT_SCOPE"
        overall_explanation = (
            f"Screened {len(findings)} candidate project(s). Candidate works share geographic cluster "
            f"({closest_distance}m), but describe distinct scope or work categories."
        )
        overall_rec = highest_finding.humanVerificationRecommendation
    elif "SPATIAL_PROXIMITY_UNVERIFIED_SCOPE" in usable_categories:
        overall_category = "SPATIAL_PROXIMITY_UNVERIFIED_SCOPE"
        overall_explanation = (
            f"Screened {len(findings)} candidate project(s). Candidate works exhibit spatial proximity "
            f"({closest_distance}m), but scope descriptions are unavailable to evaluate overlap."
        )
        overall_rec = highest_finding.humanVerificationRecommendation
    elif "TEXTUAL_SIMILARITY_UNVERIFIED_LOCATION" in usable_categories:
        overall_category = "TEXTUAL_SIMILARITY_UNVERIFIED_LOCATION"
        overall_explanation = (
            f"Screened {len(findings)} candidate project(s). Textual scope similarity identified, "
            f"but geographic coordinates are unavailable to establish spatial proximity."
        )
        overall_rec = highest_finding.humanVerificationRecommendation
    elif "TEXTUAL_SIMILARITY_DISPERSED" in usable_categories:
        overall_category = "TEXTUAL_SIMILARITY_DISPERSED"
        overall_explanation = (
            f"Screened {len(findings)} candidate project(s). Textual scope similarity identified, "
            f"but candidates are geographically dispersed outside neighborhood buffer."
        )
        overall_rec = highest_finding.humanVerificationRecommendation
    else:
        overall_category = "DISTINCT_WORKS"
        overall_explanation = (
            f"Screened {len(findings)} candidate project(s). All evaluated works demonstrate distinct "
            f"geographic coordinates and scope descriptions."
        )
        overall_rec = "Routine field verification; no significant overlap identified."

    # Confidence calibration reflecting comparison coverage & input quality
    has_exact_coords = (
        highest_finding.spatialDistanceMeters is not None
        and project_master.coordinates is not None
        and getattr(project_master.coordinates, "locationPrecision", None) == "EXACT_GPS"
    )
    has_valid_text = highest_finding.textualSimilarityScore is not None
    has_coords = highest_finding.spatialDistanceMeters is not None

    if has_coords and has_valid_text:
        confidence = 0.75 if has_exact_coords else 0.50
    elif has_coords and not has_valid_text:
        confidence = 0.35  # Conservative confidence for spatial-only comparison
    elif not has_coords and has_valid_text:
        confidence = 0.35  # Conservative confidence for text-only comparison
    else:
        confidence = 0.30

    observed_values = {
        "screenedCandidatesCount": len(findings),
        "usableCandidatesCount": len(usable_findings),
        "highestMatchRiskScore": highest_risk_score,
        "closestDistanceMeters": closest_distance,
        "topCandidateProjectId": highest_finding.candidateProjectId,
        "topCandidateWorkCode": highest_finding.workCode,
        "topCandidateProximityBand": highest_finding.spatialProximityBand,
        "topCandidateTextSimilarity": highest_finding.textualSimilarityScore,
    }

    comparison_basis = (
        f"Spatial proximity buffer (strict: 50m, cluster: 100m, neighborhood: 250m) and lexical token "
        f"containment across {len(usable_findings)} usable candidate(s) (of {len(findings)} screened)."
    )

    return DuplicateDetectionEngineResult(
        status="EVALUATED",
        score=highest_risk_score,
        confidence=confidence,
        confidenceNote="Deterministic spatial geodesic and lexical similarity estimate for synthetic evaluation.",
        limitations=limitations,
        supportingEvidenceRefs=screened_evidence_refs,
        supportingProjectRefs=proximate_project_refs,
        supportingRecordRefs=[],
        findingCategory=overall_category,
        explanation=overall_explanation,
        screenedCandidatesCount=len(findings),
        highestRiskScore=highest_risk_score,
        closestDistanceMeters=closest_distance,
        observedValues=observed_values,
        comparisonBasis=comparison_basis,
        humanVerificationRecommendation=overall_rec,
        findings=findings,
    )
