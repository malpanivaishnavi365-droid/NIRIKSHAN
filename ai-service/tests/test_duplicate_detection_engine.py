import json
import math
import sys
import unittest
from pathlib import Path
from unittest.mock import MagicMock

# Lightweight stubs for external packages when running in uninstalled/scaffold environments
if "pydantic" not in sys.modules:
    class MockBaseModel:
        def __init__(self, **kwargs):
            for k, v in kwargs.items():
                setattr(self, k, v)
        def dict(self, *args, **kwargs):
            return {k: v for k, v in self.__dict__.items() if not k.startswith("_")}
    mock_pydantic = MagicMock()
    mock_pydantic.BaseModel = MockBaseModel
    mock_pydantic.Field = lambda default=None, default_factory=None: default if default is not None else (default_factory() if default_factory else None)
    sys.modules["pydantic"] = mock_pydantic

if "pydantic_settings" not in sys.modules:
    mock_settings = MagicMock()
    mock_settings.BaseSettings = sys.modules["pydantic"].BaseModel
    sys.modules["pydantic_settings"] = mock_settings

AI_SERVICE_DIR = Path(__file__).resolve().parent.parent
if str(AI_SERVICE_DIR) not in sys.path:
    sys.path.insert(0, str(AI_SERVICE_DIR))

from app.engines.duplicate_detection import (
    _calculate_haversine_distance,
    _calculate_spatial_score,
    _calculate_text_similarity,
    _is_finite_number,
    _is_text_meaningful,
    _tokenize,
    _validate_coordinates,
    evaluate_duplicate_risk,
)
from app.engines.orchestrator import run_assessment
from app.schemas.assessment import (
    AssessmentContext,
    Coordinates,
    CostAnalysisItemInput,
    DuplicateCandidateProjectInput,
    DuplicateDetectionEngineResult,
    DuplicateMatchFinding,
    EngineResult,
    FinancialsInput,
    PeerGroupStatisticsInput,
    PhotoEvidenceInput,
    ProjectAssessmentRequest,
    ProjectMasterInput,
    ProximityThresholds,
    ReportedContractorRecordInput,
    TimelineInput,
)

FIXTURES_PATH = Path(__file__).resolve().parent.parent.parent / "synthetic-data" / "fixtures" / "assessment_requests.json"


def _build_request_from_fixture(fix: dict) -> ProjectAssessmentRequest:
    ctx = AssessmentContext(**fix["assessmentContext"])
    pm_dict = fix["projectMaster"].copy()
    if pm_dict.get("coordinates"):
        pm_dict["coordinates"] = Coordinates(**pm_dict["coordinates"])
    if pm_dict.get("proximityThresholdsMeters"):
        pm_dict["proximityThresholdsMeters"] = ProximityThresholds(**pm_dict["proximityThresholdsMeters"])
    pm = ProjectMasterInput(**pm_dict)

    fin = FinancialsInput(**fix["financials"])
    cost_items = []
    for ci in fix.get("costAnalysisItems", []):
        ci_copy = ci.copy()
        if ci_copy.get("peerGroupStatistics"):
            ci_copy["peerGroupStatistics"] = PeerGroupStatisticsInput(**ci_copy["peerGroupStatistics"])
        cost_items.append(CostAnalysisItemInput(**ci_copy))

    candidates = []
    for c in fix.get("duplicateCandidateProjects", []):
        c_copy = c.copy()
        if c_copy.get("coordinates"):
            c_copy["coordinates"] = Coordinates(**c_copy["coordinates"])
        candidates.append(DuplicateCandidateProjectInput(**c_copy))

    timeline = TimelineInput(**fix["timeline"]) if fix.get("timeline") else None
    contractor = ReportedContractorRecordInput(**fix["reportedContractorRecord"]) if fix.get("reportedContractorRecord") else None
    photos = [PhotoEvidenceInput(**pe) for pe in fix.get("photoEvidence", [])]

    return ProjectAssessmentRequest(
        assessmentContext=ctx,
        projectMaster=pm,
        financials=fin,
        costAnalysisItems=cost_items,
        duplicateCandidateProjects=candidates,
        timeline=timeline,
        reportedContractorRecord=contractor,
        photoEvidence=photos,
    )


class TestDuplicateDetectionEngine(unittest.TestCase):

    def setUp(self):
        self.default_pm = ProjectMasterInput(
            title="Construction of CC Road and Drain in Baragaon",
            description="500m concrete pavement and side drain",
            workCategory="ROADS",
            district="Varanasi",
            state="Uttar Pradesh",
            coordinates=Coordinates(latitude=25.4851, longitude=82.8122, locationPrecision="EXACT_GPS"),
            proximityThresholdsMeters=ProximityThresholds(strictPoint=50, clusterBuffer=100, neighborhoodBuffer=250),
        )

        self.default_cand = DuplicateCandidateProjectInput(
            candidateProjectId="proj-cand-vns-9021",
            workCode="MPLADS-2022-VNS-0118",
            title="Pavement of CC road near Baragaon Panchayat Ghar",
            description="Interlocking CC road pavement in Baragaon",
            workCategory="ROADS",
            coordinates=Coordinates(latitude=25.4854, longitude=82.8126, locationPrecision="EXACT_GPS"),
            sanctionYear=2022,
            evidenceRefs=["ev-mb-entry-cand-proj-cand-vns-9021"],
        )

    # -----------------------------------------------------------------------
    # 1. Spatial Math: Identical Coordinates
    # -----------------------------------------------------------------------
    def test_01_identical_coordinates_strict_point_maximum_score(self):
        """Identical coordinates (d=0m) yields strict point band with maximum 100.0 spatial score."""
        dist = _calculate_haversine_distance(25.4851, 82.8122, 25.4851, 82.8122)
        self.assertAlmostEqual(dist, 0.0, places=4)

        score, band = _calculate_spatial_score(dist, ProximityThresholds())
        self.assertEqual(band, "STRICT_POINT")
        self.assertEqual(score, 100.0)

    # -----------------------------------------------------------------------
    # 2. Spatial Math: Strict Point Boundary
    # -----------------------------------------------------------------------
    def test_02_strict_point_boundary_score(self):
        """Distance exactly at strictPoint threshold (50m) yields 90.0 score."""
        score, band = _calculate_spatial_score(50.0, ProximityThresholds(strictPoint=50, clusterBuffer=100, neighborhoodBuffer=250))
        self.assertEqual(band, "STRICT_POINT")
        self.assertEqual(score, 90.0)

    # -----------------------------------------------------------------------
    # 3. Spatial Math: Cluster Buffer Boundary
    # -----------------------------------------------------------------------
    def test_03_cluster_buffer_boundary_score(self):
        """Distance exactly at clusterBuffer threshold (100m) yields 60.0 score."""
        score, band = _calculate_spatial_score(100.0, ProximityThresholds(strictPoint=50, clusterBuffer=100, neighborhoodBuffer=250))
        self.assertEqual(band, "CLUSTER_BUFFER")
        self.assertEqual(score, 60.0)

    # -----------------------------------------------------------------------
    # 4. Spatial Math: Neighborhood Buffer Boundary
    # -----------------------------------------------------------------------
    def test_04_neighborhood_buffer_boundary_score(self):
        """Distance exactly at neighborhoodBuffer threshold (250m) yields 20.0 score."""
        score, band = _calculate_spatial_score(250.0, ProximityThresholds(strictPoint=50, clusterBuffer=100, neighborhoodBuffer=250))
        self.assertEqual(band, "NEIGHBORHOOD_BUFFER")
        self.assertEqual(score, 20.0)

    # -----------------------------------------------------------------------
    # 5. Spatial Math: Out of Proximity
    # -----------------------------------------------------------------------
    def test_05_out_of_proximity_zero_score(self):
        """Distance beyond neighborhoodBuffer (>250m) yields 0.0 spatial score and OUT_OF_PROXIMITY."""
        score, band = _calculate_spatial_score(500.0, ProximityThresholds(strictPoint=50, clusterBuffer=100, neighborhoodBuffer=250))
        self.assertEqual(band, "OUT_OF_PROXIMITY")
        self.assertEqual(score, 0.0)

    # -----------------------------------------------------------------------
    # 6. Haversine Precision: Known Geodesic Benchmark
    # -----------------------------------------------------------------------
    def test_06_haversine_known_geodesic_benchmark(self):
        """Haversine distance between 25.4851, 82.8122 and 25.4854, 82.8126 is ~52.2 meters."""
        dist = _calculate_haversine_distance(25.4851, 82.8122, 25.4854, 82.8126)
        self.assertAlmostEqual(dist, 52.20, delta=0.5)

    # -----------------------------------------------------------------------
    # 7. Coordinate Validation: Missing or None Coordinates
    # -----------------------------------------------------------------------
    def test_07_coordinate_validation_missing_coordinates(self):
        """None coordinates safely return UNKNOWN_COORDINATES with 0.0 spatial score."""
        self.assertIsNone(_validate_coordinates(None))
        score, band = _calculate_spatial_score(None, ProximityThresholds())
        self.assertEqual(band, "UNKNOWN_COORDINATES")
        self.assertEqual(score, 0.0)

    # -----------------------------------------------------------------------
    # 8. Coordinate Validation: Rejection of NaN, Inf, and Booleans
    # -----------------------------------------------------------------------
    def test_08_coordinate_validation_rejects_nan_inf_bool(self):
        """Defensive finite check rejects NaN, Infinity, and Python booleans."""
        self.assertFalse(_is_finite_number(float("nan")))
        self.assertFalse(_is_finite_number(float("inf")))
        self.assertFalse(_is_finite_number(float("-inf")))
        self.assertFalse(_is_finite_number(True))
        self.assertFalse(_is_finite_number(False))
        self.assertFalse(_is_finite_number("25.3"))

        bad_coords = Coordinates(latitude=float("nan"), longitude=82.8122)
        self.assertIsNone(_validate_coordinates(bad_coords))

    # -----------------------------------------------------------------------
    # 9. Coordinate Validation: Rejection of Out-of-Range WGS-84 Coordinates
    # -----------------------------------------------------------------------
    def test_09_coordinate_validation_out_of_range(self):
        """Rejects latitude outside [-90, 90] and longitude outside [-180, 180]."""
        self.assertIsNone(_validate_coordinates(Coordinates(latitude=95.0, longitude=82.0)))
        self.assertIsNone(_validate_coordinates(Coordinates(latitude=-95.0, longitude=82.0)))
        self.assertIsNone(_validate_coordinates(Coordinates(latitude=25.0, longitude=190.0)))
        self.assertIsNone(_validate_coordinates(Coordinates(latitude=25.0, longitude=-190.0)))

    # -----------------------------------------------------------------------
    # 10. Text Similarity: Identical Titles
    # -----------------------------------------------------------------------
    def test_10_text_similarity_identical_titles(self):
        """Identical text returns similarity 1.0."""
        sim = _calculate_text_similarity("Construction of CC Road", None, "Construction of CC Road", None)
        self.assertEqual(sim, 1.0)

    # -----------------------------------------------------------------------
    # 11. Text Similarity: Disjoint Phrasing
    # -----------------------------------------------------------------------
    def test_11_text_similarity_disjoint_titles(self):
        """Completely disjoint titles return 0.0 similarity."""
        sim = _calculate_text_similarity("Deep Borewell Pump", None, "Solar Street Light", None)
        self.assertEqual(sim, 0.0)

    # -----------------------------------------------------------------------
    # 12. Text Similarity: Stopwords Filtering and Containment
    # -----------------------------------------------------------------------
    def test_12_text_similarity_stopwords_filtering(self):
        """Administrative stopwords like 'construction', 'of', 'and' are filtered."""
        toks = _tokenize("Construction of CC Road and Drain in Village Baragaon")
        self.assertNotIn("construction", toks)
        self.assertNotIn("of", toks)
        self.assertNotIn("and", toks)
        self.assertIn("cc", toks)
        self.assertIn("road", toks)
        self.assertIn("drain", toks)
        self.assertIn("baragaon", toks)

    # -----------------------------------------------------------------------
    # 13. Text Similarity: Description Blending
    # -----------------------------------------------------------------------
    def test_13_text_similarity_blends_descriptions_when_present(self):
        """When descriptions are present in both, text similarity blends title and description."""
        sim_with_desc = _calculate_text_similarity(
            "CC Road Pavement",
            "500m concrete road in Baragaon village",
            "CC Road Pavement",
            "500m concrete road in Baragaon village",
        )
        self.assertEqual(sim_with_desc, 1.0)

    # -----------------------------------------------------------------------
    # 14. Category Gating: Same Category Allows High Risk
    # -----------------------------------------------------------------------
    def test_14_category_gating_same_category_allows_high_risk(self):
        """When categories match (ROADS == ROADS), high spatial and text similarity yields high score."""
        res = evaluate_duplicate_risk(self.default_pm, [self.default_cand])
        self.assertEqual(res.status, "EVALUATED")
        self.assertGreater(res.score, 60.0)
        self.assertEqual(res.findingCategory, "POTENTIAL_DUPLICATE_SCOPE")

    # -----------------------------------------------------------------------
    # 15. Category Gating: Distinct Categories Cap Risk Score at <= 20.0
    # -----------------------------------------------------------------------
    def test_15_category_gating_distinct_category_suppression(self):
        """When categories differ (e.g. ROADS vs DRINKING_WATER), risk score is capped at <= 20.0."""
        water_cand = DuplicateCandidateProjectInput(
            candidateProjectId="proj-cand-water-1",
            workCode="MPLADS-2022-VNS-0099",
            title="Installation of Deep Submersible Pump in Baragaon",
            workCategory="DRINKING_WATER",
            coordinates=Coordinates(latitude=25.4852, longitude=82.8123, locationPrecision="EXACT_GPS"),
            sanctionYear=2022,
        )
        res = evaluate_duplicate_risk(self.default_pm, [water_cand])
        self.assertEqual(res.status, "EVALUATED")
        self.assertLessEqual(res.score, 20.0)
        self.assertEqual(res.findingCategory, "SPATIAL_CLUSTER_DIFFERENT_SCOPE")
        self.assertFalse(res.findings[0].categoryMatch)

    # -----------------------------------------------------------------------
    # 16. Classification: Spatial Cluster Different Scope
    # -----------------------------------------------------------------------
    def test_16_classification_spatial_cluster_different_scope(self):
        """Same category with high spatial proximity but distinct scope yields SPATIAL_CLUSTER_DIFFERENT_SCOPE."""
        distinct_road = DuplicateCandidateProjectInput(
            candidateProjectId="proj-cand-vns-9022",
            workCode="MPLADS-2023-VNS-0500",
            title="Culvert Bridge Reconstruction on Highway Canal",
            workCategory="ROADS",
            coordinates=Coordinates(latitude=25.4853, longitude=82.8125, locationPrecision="EXACT_GPS"),
            sanctionYear=2023,
        )
        res = evaluate_duplicate_risk(self.default_pm, [distinct_road])
        self.assertEqual(res.status, "EVALUATED")
        self.assertEqual(res.findingCategory, "SPATIAL_CLUSTER_DIFFERENT_SCOPE")

    # -----------------------------------------------------------------------
    # 17. Classification: Textual Similarity Dispersed
    # -----------------------------------------------------------------------
    def test_17_classification_textual_similarity_dispersed(self):
        """High textual similarity but distant location (>250m) yields TEXTUAL_SIMILARITY_DISPERSED."""
        distant_road = DuplicateCandidateProjectInput(
            candidateProjectId="proj-cand-vns-9023",
            workCode="MPLADS-2021-VNS-0044",
            title="Construction of CC Road and Drain in Baragaon",
            workCategory="ROADS",
            coordinates=Coordinates(latitude=25.5500, longitude=82.9000, locationPrecision="EXACT_GPS"),  # ~10 km away
            sanctionYear=2021,
        )
        res = evaluate_duplicate_risk(self.default_pm, [distant_road])
        self.assertEqual(res.status, "EVALUATED")
        self.assertEqual(res.findingCategory, "TEXTUAL_SIMILARITY_DISPERSED")
        self.assertLessEqual(res.score, 50.0)

    # -----------------------------------------------------------------------
    # 18. Classification: Distinct Works
    # -----------------------------------------------------------------------
    def test_18_classification_distinct_works(self):
        """Different scope and distant location yields DISTINCT_WORKS with low score."""
        distant_hall = DuplicateCandidateProjectInput(
            candidateProjectId="proj-cand-vns-9024",
            workCode="MPLADS-2020-VNS-0010",
            title="Construction of Community Hall in Pindra",
            workCategory="COMMUNITY_HALL",
            coordinates=Coordinates(latitude=25.6000, longitude=83.0000, locationPrecision="EXACT_GPS"),
            sanctionYear=2020,
        )
        res = evaluate_duplicate_risk(self.default_pm, [distant_hall])
        self.assertEqual(res.status, "EVALUATED")
        self.assertEqual(res.findingCategory, "DISTINCT_WORKS")
        self.assertEqual(res.score, 0.0)

    # -----------------------------------------------------------------------
    # 19. Empty Candidates List Handling
    # -----------------------------------------------------------------------
    def test_19_empty_candidates_returns_insufficient_data(self):
        """Empty candidate list returns INSUFFICIENT_DATA and None score."""
        res = evaluate_duplicate_risk(self.default_pm, [])
        self.assertEqual(res.status, "INSUFFICIENT_DATA")
        self.assertIsNone(res.score)
        self.assertIsNone(res.confidence)
        self.assertIn("No duplicate candidate projects", res.limitations)

    # -----------------------------------------------------------------------
    # 20. Confidence Calibration Across Coordinate Precision
    # -----------------------------------------------------------------------
    def test_20_confidence_calibration(self):
        """EXACT_GPS yields 0.75, approximate yields 0.50, missing coordinates yields 0.35."""
        # Exact GPS
        res_exact = evaluate_duplicate_risk(self.default_pm, [self.default_cand])
        self.assertEqual(res_exact.confidence, 0.75)

        # Approximate coordinates
        pm_approx = ProjectMasterInput(
            title=self.default_pm.title,
            workCategory=self.default_pm.workCategory,
            district="Varanasi",
            state="Uttar Pradesh",
            coordinates=Coordinates(latitude=25.4851, longitude=82.8122, locationPrecision="APPROXIMATE_VILLAGE"),
        )
        cand_approx = DuplicateCandidateProjectInput(
            candidateProjectId="proj-cand-1",
            workCode="WC-01",
            title=self.default_cand.title,
            workCategory="ROADS",
            coordinates=Coordinates(latitude=25.4854, longitude=82.8126, locationPrecision="APPROXIMATE_VILLAGE"),
        )
        res_approx = evaluate_duplicate_risk(pm_approx, [cand_approx])
        self.assertEqual(res_approx.confidence, 0.50)

        # Missing coordinates (text-only)
        pm_no_coords = ProjectMasterInput(
            title=self.default_pm.title,
            workCategory=self.default_pm.workCategory,
            district="Varanasi",
            state="Uttar Pradesh",
            coordinates=None,
        )
        res_no_coords = evaluate_duplicate_risk(pm_no_coords, [self.default_cand])
        self.assertEqual(res_no_coords.confidence, 0.35)

    # -----------------------------------------------------------------------
    # 21. Multiple Candidates Aggregation
    # -----------------------------------------------------------------------
    def test_21_multiple_candidates_aggregates_highest_risk(self):
        """When multiple candidates are provided, highest risk candidate governs score."""
        distant_cand = DuplicateCandidateProjectInput(
            candidateProjectId="proj-cand-distant",
            workCode="MPLADS-2020-VNS-0010",
            title="Community Hall in Pindra",
            workCategory="COMMUNITY_HALL",
            coordinates=Coordinates(latitude=25.6000, longitude=83.0000, locationPrecision="EXACT_GPS"),
        )
        res = evaluate_duplicate_risk(self.default_pm, [distant_cand, self.default_cand])
        self.assertEqual(res.status, "EVALUATED")
        self.assertEqual(res.screenedCandidatesCount, 2)
        self.assertEqual(res.score, res.highestRiskScore)
        self.assertEqual(res.observedValues["topCandidateWorkCode"], self.default_cand.workCode)
        self.assertEqual(res.closestDistanceMeters, 52.2)

    # -----------------------------------------------------------------------
    # 22. Reference Segregation: Evidence vs Project vs Record
    # -----------------------------------------------------------------------
    def test_22_reference_segregation_guarantees(self):
        """Candidate IDs use 'proj-', evidence refs use 'ev-', supportingRecordRefs is empty."""
        res = evaluate_duplicate_risk(self.default_pm, [self.default_cand])
        self.assertEqual(res.supportingRecordRefs, [])

        for pref in res.supportingProjectRefs:
            self.assertTrue(pref.startswith("proj-"), f"Project ref missing 'proj-': {pref}")
            self.assertFalse(pref.startswith("ev-"))

        for eref in res.supportingEvidenceRefs:
            self.assertTrue(eref.startswith("ev-"), f"Evidence ref missing 'ev-': {eref}")
            self.assertFalse(eref.startswith("proj-"))

    # -----------------------------------------------------------------------
    # 23. Explainability and Recommendations Neutrality
    # -----------------------------------------------------------------------
    def test_23_explainability_and_neutral_recommendations(self):
        """Recommendations provide actionable, neutral decision support without accusing fraud."""
        res = evaluate_duplicate_risk(self.default_pm, [self.default_cand])
        self.assertIn("physical boundary inspection", res.humanVerificationRecommendation)
        self.assertNotIn("fraud", res.humanVerificationRecommendation.lower())
        self.assertNotIn("guilt", res.humanVerificationRecommendation.lower())
        self.assertIn("Point proximity does not establish linear or polygon footprint overlap", res.limitations)

    # -----------------------------------------------------------------------
    # 24. Orchestrator Integration: Project 1 Full Assessment
    # -----------------------------------------------------------------------
    def test_24_orchestrator_project_1_full_assessment(self):
        """Project 1 runs through orchestrator with Engine 4 EVALUATED, setting duplicateSpatialFound=True."""
        with open(FIXTURES_PATH, "r", encoding="utf-8") as f:
            fixtures = json.load(f)

        req = _build_request_from_fixture(fixtures[0])
        response = run_assessment(req)

        self.assertEqual(response.engineResults.duplicateRisk.status, "EVALUATED")
        self.assertEqual(response.engineResults.duplicateRisk.score, 73.31)
        self.assertEqual(response.engineResults.duplicateRisk.findingCategory, "POTENTIAL_DUPLICATE_SCOPE")
        self.assertTrue(response.crossEvidenceTriangulation.duplicateSpatialFound)

        # VerificationPriorityScore includes all 5 engines (Cost=0.20, Dup=0.25, Delay=0.15, Prog=0.20, Vis=0.20) -> 49.40 MODERATE
        self.assertEqual(response.assessmentSummary.verificationPriorityScore, 49.4)
        self.assertEqual(response.assessmentSummary.priorityLevel, "MODERATE")
        self.assertEqual(response.assessmentSummary.dataCompletenessIndex, 1.0)
        self.assertEqual(response.assessmentSummary.completenessStatus, "COMPLETE_EVALUATION")

        # Explainability drivers include duplicate risk
        factors = [d.factor for d in response.explainability.primaryRiskDrivers]
        self.assertIn("High Spatial Proximity and Textual Scope Overlap", factors)

        # Checkpoints include boundary inspection
        checkpoints_text = " ".join(c.checkpoint for c in response.explainability.suggestedFieldCheckpoints)
        self.assertIn("physical boundary inspection", checkpoints_text)

    # -----------------------------------------------------------------------
    # 25. Fixtures Preservation: Projects 2-5 Return INSUFFICIENT_DATA
    # -----------------------------------------------------------------------
    def test_25_fixtures_projects_2_to_5_preservation(self):
        """Projects 2 to 5 have no candidates and preserve their existing scores and DCI."""
        expected_scores = {
            "MPLADS-2024-VNS-002": (20.41, "LOW", 0.75),
            "MPLADS-2024-VNS-003": (19.83, "LOW", 0.75),
            "MPLADS-2024-VNS-004": (19.78, "LOW", 0.75),
            "MPLADS-2024-VNS-005": (6.44, "LOW", 0.75),
        }

        with open(FIXTURES_PATH, "r", encoding="utf-8") as f:
            fixtures = json.load(f)

        for fix in fixtures[1:]:
            wc = fix["assessmentContext"]["workCode"]
            req = _build_request_from_fixture(fix)
            response = run_assessment(req)

            exp_vps, exp_level, exp_dci = expected_scores[wc]
            self.assertEqual(response.engineResults.duplicateRisk.status, "INSUFFICIENT_DATA")
            self.assertIsNone(response.engineResults.duplicateRisk.score)
            self.assertFalse(response.crossEvidenceTriangulation.duplicateSpatialFound)
            self.assertEqual(response.assessmentSummary.verificationPriorityScore, exp_vps, f"VPS mismatch for {wc}")
            self.assertEqual(response.assessmentSummary.priorityLevel, exp_level, f"Level mismatch for {wc}")
            self.assertEqual(response.assessmentSummary.dataCompletenessIndex, exp_dci, f"DCI mismatch for {wc}")

    # -----------------------------------------------------------------------
    # 26. Focused Missing-Signal: Neither Signal Available
    # -----------------------------------------------------------------------
    def test_26_neither_signal_available_produces_insufficient_data(self):
        """Candidate with missing coordinates and empty/unusable title produces INSUFFICIENT_COMPARISON_DATA."""
        cand_empty = DuplicateCandidateProjectInput(
            candidateProjectId="proj-cand-empty",
            workCode="MPLADS-2022-VNS-0000",
            title="",
            description=None,
            workCategory="ROADS",
            coordinates=None,
        )
        res = evaluate_duplicate_risk(self.default_pm, [cand_empty])
        self.assertEqual(res.status, "INSUFFICIENT_DATA")
        self.assertIsNone(res.score)
        self.assertIsNone(res.confidence)
        self.assertEqual(res.findingCategory, "INSUFFICIENT_DATA")
        self.assertEqual(len(res.findings), 1)

        finding = res.findings[0]
        self.assertEqual(finding.matchCategory, "INSUFFICIENT_COMPARISON_DATA")
        self.assertIsNone(finding.matchRiskScore)
        self.assertIsNone(finding.textualSimilarityScore)
        self.assertIsNone(finding.spatialDistanceMeters)
        self.assertEqual(finding.spatialProximityBand, "UNKNOWN_COORDINATES")
        self.assertNotEqual(finding.matchCategory, "DISTINCT_WORKS")

    # -----------------------------------------------------------------------
    # 27. Focused Missing-Signal: Missing Title with Valid Coordinates (Spatial Only)
    # -----------------------------------------------------------------------
    def test_27_missing_title_with_valid_coordinates_spatial_only(self):
        """Candidate with valid coordinates but missing title produces SPATIAL_PROXIMITY_UNVERIFIED_SCOPE."""
        cand_spatial_only = DuplicateCandidateProjectInput(
            candidateProjectId="proj-cand-spatial",
            workCode="MPLADS-2022-VNS-0119",
            title="",  # Empty title
            description=None,
            workCategory="ROADS",
            coordinates=Coordinates(latitude=25.4854, longitude=82.8126, locationPrecision="EXACT_GPS"),
            sanctionYear=2022,
        )
        res = evaluate_duplicate_risk(self.default_pm, [cand_spatial_only])
        self.assertEqual(res.status, "EVALUATED")
        self.assertEqual(res.findingCategory, "SPATIAL_PROXIMITY_UNVERIFIED_SCOPE")
        self.assertNotEqual(res.findingCategory, "POTENTIAL_DUPLICATE_SCOPE")
        self.assertNotEqual(res.findingCategory, "SPATIAL_CLUSTER_DIFFERENT_SCOPE")

        finding = res.findings[0]
        self.assertEqual(finding.matchCategory, "SPATIAL_PROXIMITY_UNVERIFIED_SCOPE")
        self.assertIsNone(finding.textualSimilarityScore)  # Marked unavailable (None), not 0.0
        self.assertIsNotNone(finding.spatialDistanceMeters)
        self.assertEqual(finding.spatialProximityBand, "CLUSTER_BUFFER")

        # Score is conservative: min(50.0, spatial_score * 0.50)
        self.assertLessEqual(res.score, 50.0)
        # Conservative spatial-only confidence
        self.assertEqual(res.confidence, 0.35)
        self.assertIn("scope descriptions are unavailable", res.explanation)

    # -----------------------------------------------------------------------
    # 28. Focused Missing-Signal: Very Short Text with Valid Coordinates
    # -----------------------------------------------------------------------
    def test_28_very_short_text_with_valid_coordinates_spatial_only(self):
        """Candidate with very short placeholder text ('a', '-') treated as spatial-only."""
        cand_short = DuplicateCandidateProjectInput(
            candidateProjectId="proj-cand-short",
            workCode="MPLADS-2022-VNS-0120",
            title="a",
            description="-",
            workCategory="ROADS",
            coordinates=Coordinates(latitude=25.4852, longitude=82.8123, locationPrecision="EXACT_GPS"),
        )
        res = evaluate_duplicate_risk(self.default_pm, [cand_short])
        self.assertEqual(res.status, "EVALUATED")
        self.assertEqual(res.findingCategory, "SPATIAL_PROXIMITY_UNVERIFIED_SCOPE")
        self.assertIsNone(res.findings[0].textualSimilarityScore)
        self.assertEqual(res.confidence, 0.35)

    # -----------------------------------------------------------------------
    # 29. Focused Missing-Signal: Valid Text with Invalid Coordinates (Text Only)
    # -----------------------------------------------------------------------
    def test_29_valid_text_with_invalid_coordinates_text_only(self):
        """Candidate with strong text but invalid/missing coordinates produces TEXTUAL_SIMILARITY_UNVERIFIED_LOCATION."""
        cand_text_only = DuplicateCandidateProjectInput(
            candidateProjectId="proj-cand-text",
            workCode="MPLADS-2022-VNS-0121",
            title="Construction of CC Road and Drain in Baragaon",
            description="500m concrete pavement and side drain",
            workCategory="ROADS",
            coordinates=None,  # Missing coordinates
        )
        res = evaluate_duplicate_risk(self.default_pm, [cand_text_only])
        self.assertEqual(res.status, "EVALUATED")
        self.assertEqual(res.findingCategory, "TEXTUAL_SIMILARITY_UNVERIFIED_LOCATION")
        self.assertNotEqual(res.findingCategory, "POTENTIAL_DUPLICATE_SCOPE")

        finding = res.findings[0]
        self.assertIsNone(finding.spatialDistanceMeters)  # Marked unavailable (None), not 0.0
        self.assertEqual(finding.spatialProximityBand, "UNKNOWN_COORDINATES")
        self.assertIsNotNone(finding.textualSimilarityScore)
        self.assertGreaterEqual(finding.textualSimilarityScore, 0.50)

        # Conservative text-only score (<= 40.0) and confidence (0.35)
        self.assertLessEqual(res.score, 40.0)
        self.assertEqual(res.confidence, 0.35)
        self.assertIn("geographic coordinates are unavailable", res.explanation)

    # -----------------------------------------------------------------------
    # 30. Genuinely Dissimilar Text Supported by Valid Text Comparison
    # -----------------------------------------------------------------------
    def test_30_valid_genuinely_dissimilar_text_evaluated_as_different_scope(self):
        """When text is genuinely dissimilar and both signals are present, SPATIAL_CLUSTER_DIFFERENT_SCOPE is validly used."""
        cand_diff_scope = DuplicateCandidateProjectInput(
            candidateProjectId="proj-cand-diff-scope",
            workCode="MPLADS-2023-VNS-0400",
            title="Culvert Bridge Reconstruction on Highway Canal",
            workCategory="ROADS",
            coordinates=Coordinates(latitude=25.4853, longitude=82.8125, locationPrecision="EXACT_GPS"),
        )
        res = evaluate_duplicate_risk(self.default_pm, [cand_diff_scope])
        self.assertEqual(res.status, "EVALUATED")
        self.assertEqual(res.findingCategory, "SPATIAL_CLUSTER_DIFFERENT_SCOPE")
        # Text similarity is evaluated as a float (0.0), not None
        self.assertIsNotNone(res.findings[0].textualSimilarityScore)
        self.assertEqual(res.findings[0].textualSimilarityScore, 0.0)

    # -----------------------------------------------------------------------
    # 31. Spatial-Only Candidate Never Classified as Potential Duplicate Scope
    # -----------------------------------------------------------------------
    def test_31_spatial_only_never_potential_duplicate_scope(self):
        """Even at 5 meters distance, missing text prevents POTENTIAL_DUPLICATE_SCOPE classification."""
        cand_close_notext = DuplicateCandidateProjectInput(
            candidateProjectId="proj-cand-superclose",
            workCode="MPLADS-2024-VNS-9999",
            title="",
            workCategory="ROADS",
            coordinates=Coordinates(latitude=25.48511, longitude=82.81221, locationPrecision="EXACT_GPS"),  # ~1.5m
        )
        res = evaluate_duplicate_risk(self.default_pm, [cand_close_notext])
        self.assertEqual(res.status, "EVALUATED")
        self.assertNotEqual(res.findingCategory, "POTENTIAL_DUPLICATE_SCOPE")
        self.assertEqual(res.findingCategory, "SPATIAL_PROXIMITY_UNVERIFIED_SCOPE")
        self.assertLessEqual(res.score, 50.0)

    # -----------------------------------------------------------------------
    # 32. Spatial-Only Candidate Never Claims Different Scope Without Text Evidence
    # -----------------------------------------------------------------------
    def test_32_spatial_only_never_claims_different_scope_without_text(self):
        """Spatial proximity without text cannot claim different scope (SPATIAL_CLUSTER_DIFFERENT_SCOPE requires text)."""
        cand_notext = DuplicateCandidateProjectInput(
            candidateProjectId="proj-cand-notext-2",
            workCode="MPLADS-2024-VNS-8888",
            title="N/A",
            workCategory="ROADS",
            coordinates=Coordinates(latitude=25.4853, longitude=82.8124, locationPrecision="EXACT_GPS"),
        )
        res = evaluate_duplicate_risk(self.default_pm, [cand_notext])
        self.assertEqual(res.status, "EVALUATED")
        self.assertNotEqual(res.findingCategory, "SPATIAL_CLUSTER_DIFFERENT_SCOPE")
        self.assertEqual(res.findingCategory, "SPATIAL_PROXIMITY_UNVERIFIED_SCOPE")

    # -----------------------------------------------------------------------
    # 33. Mixed Candidate List: Unusable Candidates Ignored in Aggregation
    # -----------------------------------------------------------------------
    def test_33_mixed_candidate_list_ignores_unusable(self):
        """When candidate list contains both unusable and usable candidates, usable candidate governs result."""
        cand_unusable = DuplicateCandidateProjectInput(
            candidateProjectId="proj-cand-bad",
            workCode="MPLADS-2022-VNS-0001",
            title="",
            workCategory="ROADS",
            coordinates=None,
        )
        res = evaluate_duplicate_risk(self.default_pm, [cand_unusable, self.default_cand])
        self.assertEqual(res.status, "EVALUATED")
        self.assertEqual(res.screenedCandidatesCount, 2)
        self.assertEqual(res.observedValues["usableCandidatesCount"], 1)

        # Finding 0 is INSUFFICIENT_COMPARISON_DATA
        self.assertEqual(res.findings[0].matchCategory, "INSUFFICIENT_COMPARISON_DATA")
        self.assertIsNone(res.findings[0].matchRiskScore)

        # Finding 1 is POTENTIAL_DUPLICATE_SCOPE and governs project result
        self.assertEqual(res.findings[1].matchCategory, "POTENTIAL_DUPLICATE_SCOPE")
        self.assertEqual(res.score, res.findings[1].matchRiskScore)
        self.assertEqual(res.findingCategory, "POTENTIAL_DUPLICATE_SCOPE")

    # -----------------------------------------------------------------------
    # 34. All Unusable Candidates Produce Project-Level Insufficient Data
    # -----------------------------------------------------------------------
    def test_34_all_unusable_candidates_produce_project_level_insufficient_data(self):
        """When all candidates lack usable signals, project result is INSUFFICIENT_DATA with null score & confidence."""
        cand1 = DuplicateCandidateProjectInput(
            candidateProjectId="proj-cand-bad-1",
            workCode="MPLADS-2022-VNS-0001",
            title="",
            workCategory="ROADS",
            coordinates=None,
        )
        cand2 = DuplicateCandidateProjectInput(
            candidateProjectId="proj-cand-bad-2",
            workCode="MPLADS-2022-VNS-0002",
            title="n/a",
            workCategory="ROADS",
            coordinates=None,
        )
        res = evaluate_duplicate_risk(self.default_pm, [cand1, cand2])
        self.assertEqual(res.status, "INSUFFICIENT_DATA")
        self.assertIsNone(res.score)
        self.assertIsNone(res.confidence)
        self.assertEqual(res.findingCategory, "INSUFFICIENT_DATA")
        self.assertEqual(res.observedValues["usableCandidatesCount"], 0)
        self.assertEqual(res.supportingProjectRefs, [])

    # -----------------------------------------------------------------------
    # 35. Orchestrator Integration: Insufficient Data Engine 4 Handled Cleanly
    # -----------------------------------------------------------------------
    def test_35_orchestrator_insufficient_data_duplicate_risk_behavior(self):
        """Orchestrator attaches no duplicate risk driver and false duplicateSpatialFound when Engine 4 is INSUFFICIENT_DATA."""
        request = ProjectAssessmentRequest(
            assessmentContext=AssessmentContext(
                projectId="8b9e67d2-45e1-4cfa-81a2-3f5f3e2b109a",
                workCode="MPLADS-TEST-INSUFF",
                modelVersion="1.0.0-test",
            ),
            projectMaster=self.default_pm,
            financials=FinancialsInput(sanctionedAmount=1000000.0, cumulativeExpenditure=500000.0, claimedMilestonePct=50.0),
            duplicateCandidateProjects=[
                DuplicateCandidateProjectInput(
                    candidateProjectId="proj-cand-empty",
                    workCode="WC-EMPTY",
                    title="",
                    workCategory="ROADS",
                    coordinates=None,
                )
            ],
        )
        response = run_assessment(request)

        # Engine 4 returns INSUFFICIENT_DATA
        self.assertEqual(response.engineResults.duplicateRisk.status, "INSUFFICIENT_DATA")
        self.assertIsNone(response.engineResults.duplicateRisk.score)
        self.assertFalse(response.crossEvidenceTriangulation.duplicateSpatialFound)

        # No duplicate risk driver added to primary risk drivers
        factors = [d.factor for d in response.explainability.primaryRiskDrivers]
        for f in factors:
            self.assertNotIn("Duplicate", f)
            self.assertNotIn("Geographic Cluster", f)


if __name__ == "__main__":
    unittest.main()
