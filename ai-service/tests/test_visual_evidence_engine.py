import json
import sys
import unittest
from datetime import date, datetime, timedelta, timezone
from pathlib import Path
from unittest.mock import MagicMock

# Lightweight stubs for external packages when running in uninstalled/scaffold environments
if "pydantic" not in sys.modules:
    class MockBaseModel:
        def __init__(self, **kwargs):
            for k, v in kwargs.items():
                setattr(self, k, v)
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

from app.engines.orchestrator import run_assessment
from app.engines.visual_evidence import (
    evaluate_visual_evidence,
    hamming_distance,
    haversine_distance_meters,
    is_valid_phash,
    parse_and_normalize_timestamp,
)
from app.schemas.assessment import (
    AssessmentContext,
    Coordinates,
    ExifMetadataInput,
    FinancialsInput,
    HistoricalPhotoRecordInput,
    PhotoEvidenceInput,
    ProjectAssessmentRequest,
    ProjectMasterInput,
    TimelineInput,
)

FIXTURES_PATH = Path(__file__).resolve().parent.parent.parent / "synthetic-data" / "fixtures" / "assessment_requests.json"


def _build_request_from_fixture(fixture_dict: dict) -> ProjectAssessmentRequest:
    return ProjectAssessmentRequest(
        assessmentContext=AssessmentContext(**fixture_dict["assessmentContext"]),
        projectMaster=ProjectMasterInput(
            title=fixture_dict["projectMaster"]["title"],
            description=fixture_dict["projectMaster"].get("description"),
            workCategory=fixture_dict["projectMaster"]["workCategory"],
            district=fixture_dict["projectMaster"].get("district", "Varanasi"),
            state=fixture_dict["projectMaster"].get("state", "Uttar Pradesh"),
            coordinates=Coordinates(**fixture_dict["projectMaster"]["coordinates"]) if fixture_dict["projectMaster"].get("coordinates") else None,
        ),
        financials=FinancialsInput(**fixture_dict["financials"]),
        costAnalysisItems=fixture_dict.get("costAnalysisItems", []),
        duplicateCandidateProjects=fixture_dict.get("duplicateCandidateProjects", []),
        timeline=TimelineInput(**fixture_dict["timeline"]) if fixture_dict.get("timeline") else None,
        reportedContractorRecord=fixture_dict.get("reportedContractorRecord"),
        photoEvidence=[
            PhotoEvidenceInput(
                evidenceRef=p["evidenceRef"],
                claimedStage=p["claimedStage"],
                pHash=p.get("pHash"),
                exif=ExifMetadataInput(**p["exif"]) if p.get("exif") else None,
                secureStreamToken=p.get("secureStreamToken"),
            )
            for p in fixture_dict.get("photoEvidence", [])
        ],
        historicalPhotoRecords=[],
    )


class TestVisualEvidenceEngine(unittest.TestCase):

    def setUp(self):
        self.default_pm = ProjectMasterInput(
            title="Construction of Community Hall",
            workCategory="COMMUNITY_BUILDINGS",
            coordinates=Coordinates(latitude=25.3000, longitude=82.9000),
        )
        self.default_fin = FinancialsInput(
            sanctionedAmount=1000000.0,
            cumulativeExpenditure=500000.0,
            claimedMilestonePct=50.0,
        )
        self.default_tl = TimelineInput(
            sanctionDate=date(2024, 1, 1),
            stipulatedCompletionDate=date(2024, 12, 31),
            evaluationDate=date(2024, 6, 30),
        )

    # 1. Empty and None photo lists
    def test_01_empty_photos_returns_insufficient_data(self):
        res = evaluate_visual_evidence([])
        self.assertEqual(res.status, "INSUFFICIENT_DATA")
        self.assertIsNone(res.score)
        self.assertIsNone(res.confidence)
        self.assertEqual(res.findingCategory, "INSUFFICIENT_PHOTO_EVIDENCE")

    def test_02_none_photos_returns_insufficient_data(self):
        res = evaluate_visual_evidence(None)
        self.assertEqual(res.status, "INSUFFICIENT_DATA")
        self.assertIsNone(res.score)

    # 2. GPS distance tolerance
    def test_03_correct_on_site_gps_le_100m(self):
        photo = PhotoEvidenceInput(
            evidenceRef="photo-onsite",
            claimedStage="FOUNDATION",
            pHash="3d475f157eaec0da",
            exif=ExifMetadataInput(latitude=25.3001, longitude=82.9001, captureTimestamp=datetime(2024, 5, 1, tzinfo=timezone.utc)),
        )
        res = evaluate_visual_evidence([photo], self.default_pm, self.default_fin, self.default_tl)
        self.assertEqual(res.status, "EVALUATED")
        self.assertEqual(res.trackAMetadataDiscrepancyScore, 0.0)
        self.assertEqual(res.score, 0.0)
        finding_cats = [f.category for f in res.findings]
        self.assertIn("GEOTAG_VERIFIED_ON_SITE", finding_cats)

    def test_04_periphery_gps_100m_to_500m(self):
        # ~250m offset
        photo = PhotoEvidenceInput(
            evidenceRef="photo-periph",
            claimedStage="FOUNDATION",
            pHash="3d475f157eaec0da",
            exif=ExifMetadataInput(latitude=25.3022, longitude=82.9000, captureTimestamp=datetime(2024, 5, 1, tzinfo=timezone.utc)),
        )
        res = evaluate_visual_evidence([photo], self.default_pm, self.default_fin, self.default_tl)
        self.assertEqual(res.status, "EVALUATED")
        self.assertEqual(res.trackAMetadataDiscrepancyScore, 20.0)
        finding_cats = [f.category for f in res.findings]
        self.assertIn("GEOTAG_PERIPHERY_WARNING", finding_cats)

    def test_05_out_of_tolerance_gps_gt_500m(self):
        # ~1.1km offset
        photo = PhotoEvidenceInput(
            evidenceRef="photo-far",
            claimedStage="FOUNDATION",
            pHash="3d475f157eaec0da",
            exif=ExifMetadataInput(latitude=25.3100, longitude=82.9000, captureTimestamp=datetime(2024, 5, 1, tzinfo=timezone.utc)),
        )
        res = evaluate_visual_evidence([photo], self.default_pm, self.default_fin, self.default_tl)
        self.assertEqual(res.status, "EVALUATED")
        self.assertEqual(res.trackAMetadataDiscrepancyScore, 40.0)
        finding_cats = [f.category for f in res.findings]
        self.assertIn("GEOTAG_OUT_OF_TOLERANCE", finding_cats)

    # 3. Missing GPS and EXIF neutrality
    def test_06_missing_gps_neutral_score(self):
        photo = PhotoEvidenceInput(
            evidenceRef="photo-nogps",
            claimedStage="FOUNDATION",
            pHash="3d475f157eaec0da",
            exif=ExifMetadataInput(latitude=None, longitude=None, captureTimestamp=datetime(2024, 5, 1, tzinfo=timezone.utc)),
        )
        res = evaluate_visual_evidence([photo], self.default_pm, self.default_fin, self.default_tl)
        self.assertEqual(res.status, "EVALUATED")
        self.assertEqual(res.trackAMetadataDiscrepancyScore, 0.0)
        finding_cats = [f.category for f in res.findings]
        self.assertIn("GEOTAG_UNAVAILABLE", finding_cats)

    def test_07_missing_exif_neutral_score_with_reduced_confidence(self):
        photo = PhotoEvidenceInput(
            evidenceRef="photo-noexif",
            claimedStage="FOUNDATION",
            pHash="3d475f157eaec0da",
            exif=None,
        )
        res = evaluate_visual_evidence([photo], self.default_pm, self.default_fin, self.default_tl)
        self.assertEqual(res.status, "EVALUATED")
        self.assertIsNone(res.trackAMetadataDiscrepancyScore)
        self.assertEqual(res.confidence, 0.40)
        finding_cats = [f.category for f in res.findings]
        self.assertIn("METADATA_UNAVAILABLE", finding_cats)

    def test_08_missing_project_coordinates_skips_spatial_check_safely(self):
        pm_nocoord = ProjectMasterInput(title="Road Work", workCategory="ROADS", coordinates=None)
        photo = PhotoEvidenceInput(
            evidenceRef="photo-coord",
            claimedStage="FOUNDATION",
            pHash="3d475f157eaec0da",
            exif=ExifMetadataInput(latitude=25.3000, longitude=82.9000, captureTimestamp=datetime(2024, 5, 1, tzinfo=timezone.utc)),
        )
        res = evaluate_visual_evidence([photo], pm_nocoord, self.default_fin, self.default_tl)
        self.assertEqual(res.status, "EVALUATED")
        self.assertEqual(res.trackAMetadataDiscrepancyScore, 0.0)

    def test_09_invalid_coordinates_handled_safely(self):
        # Out of WGS-84 range
        dist = haversine_distance_meters(95.0, 82.0, 25.0, 82.0)
        self.assertIsNone(dist)

    # 4. Temporal consistency
    def test_10_baseline_photo_pre_sanction_date_informational(self):
        photo = PhotoEvidenceInput(
            evidenceRef="photo-baseline",
            claimedStage="PRE_CONSTRUCTION",
            pHash="3d475f157eaec0da",
            exif=ExifMetadataInput(latitude=25.3000, longitude=82.9000, captureTimestamp=datetime(2023, 11, 15, tzinfo=timezone.utc)),
        )
        res = evaluate_visual_evidence([photo], self.default_pm, FinancialsInput(sanctionedAmount=1000000.0, claimedMilestonePct=5.0), self.default_tl)
        self.assertEqual(res.status, "EVALUATED")
        self.assertEqual(res.trackAMetadataDiscrepancyScore, 0.0)
        finding_cats = [f.category for f in res.findings]
        self.assertIn("BASELINE_OR_PRE_SANCTION_PHOTO", finding_cats)

    def test_11_future_timestamp_beyond_24h_tolerance_flagged(self):
        # stipulated date is 2024-12-31. Photo timestamp is 2025-01-15 (>24h future)
        photo = PhotoEvidenceInput(
            evidenceRef="photo-future",
            claimedStage="FOUNDATION",
            pHash="3d475f157eaec0da",
            exif=ExifMetadataInput(latitude=25.3000, longitude=82.9000, captureTimestamp=datetime(2025, 1, 15, tzinfo=timezone.utc)),
        )
        res = evaluate_visual_evidence([photo], self.default_pm, self.default_fin, self.default_tl)
        self.assertEqual(res.status, "EVALUATED")
        self.assertEqual(res.trackAMetadataDiscrepancyScore, 35.0)
        finding_cats = [f.category for f in res.findings]
        self.assertIn("FUTURE_TIMESTAMP_ANOMALY", finding_cats)

    def test_12_valid_timestamp_within_window_no_anomaly(self):
        photo = PhotoEvidenceInput(
            evidenceRef="photo-normal",
            claimedStage="FOUNDATION",
            pHash="3d475f157eaec0da",
            exif=ExifMetadataInput(latitude=25.3000, longitude=82.9000, captureTimestamp=datetime(2024, 4, 15, tzinfo=timezone.utc)),
        )
        res = evaluate_visual_evidence([photo], self.default_pm, self.default_fin, self.default_tl)
        self.assertEqual(res.trackAMetadataDiscrepancyScore, 0.0)

    def test_13_timezone_aware_normalization(self):
        dt = parse_and_normalize_timestamp("2024-05-15T10:00:00+05:30")
        self.assertIsNotNone(dt)
        self.assertEqual(dt.tzinfo, timezone.utc)
        self.assertEqual(dt.hour, 4)
        self.assertEqual(dt.minute, 30)

    def test_14_missing_timeline_skips_temporal_check_safely(self):
        photo = PhotoEvidenceInput(
            evidenceRef="photo-notl",
            claimedStage="FOUNDATION",
            pHash="3d475f157eaec0da",
            exif=ExifMetadataInput(latitude=25.3000, longitude=82.9000, captureTimestamp=datetime(2024, 5, 1, tzinfo=timezone.utc)),
        )
        res = evaluate_visual_evidence([photo], self.default_pm, self.default_fin, None)
        self.assertEqual(res.status, "EVALUATED")

    # 5. Reported stage vs claimed milestone progress
    def test_15_aligned_reported_stages_across_milestones(self):
        stages_milestones = [
            ("PRE_CONSTRUCTION", 5.0),
            ("FOUNDATION", 30.0),
            ("SUPERSTRUCTURE", 60.0),
            ("FINISHING", 85.0),
            ("COMPLETED", 98.0),
        ]
        for stg, pct in stages_milestones:
            photo = PhotoEvidenceInput(evidenceRef="p", claimedStage=stg)
            fin = FinancialsInput(sanctionedAmount=1000000.0, claimedMilestonePct=pct)
            res = evaluate_visual_evidence([photo], financials=fin)
            self.assertEqual(res.trackBStageDiscrepancyScore, 0.0, f"Failed for stage {stg} at {pct}%")
            self.assertEqual(res.findingCategory, "STAGE_PROGRESS_ALIGNED")

    def test_16_moderate_reported_stage_deficit_one_stage_gap(self):
        # Claiming 85% progress (FINISHING expected), but reporting SUPERSTRUCTURE (1 stage gap)
        photo = PhotoEvidenceInput(evidenceRef="p-gap1", claimedStage="SUPERSTRUCTURE")
        fin = FinancialsInput(sanctionedAmount=1000000.0, claimedMilestonePct=85.0)
        res = evaluate_visual_evidence([photo], financials=fin)
        self.assertEqual(res.trackBStageDiscrepancyScore, 30.0)
        self.assertEqual(res.findingCategory, "REPORTED_STAGE_DEFICIT")

    def test_17_critical_reported_stage_deficit_two_or_more_stage_gaps(self):
        # Claiming 95% progress (COMPLETED expected), but reporting FOUNDATION (>=2 stage gap)
        photo = PhotoEvidenceInput(evidenceRef="p-gap2", claimedStage="FOUNDATION")
        fin = FinancialsInput(sanctionedAmount=1000000.0, claimedMilestonePct=95.0)
        res = evaluate_visual_evidence([photo], financials=fin)
        self.assertEqual(res.trackBStageDiscrepancyScore, 70.0)
        self.assertEqual(res.findingCategory, "REPORTED_STAGE_DEFICIT")

    def test_18_reported_stage_leads_progress_flagged(self):
        # Claiming 10% progress, but reporting COMPLETED
        photo = PhotoEvidenceInput(evidenceRef="p-lead", claimedStage="COMPLETED")
        fin = FinancialsInput(sanctionedAmount=1000000.0, claimedMilestonePct=10.0)
        res = evaluate_visual_evidence([photo], financials=fin)
        self.assertEqual(res.trackBStageDiscrepancyScore, 15.0)
        self.assertEqual(res.findingCategory, "REPORTED_STAGE_LEADS_PROGRESS")

    def test_19_unknown_or_missing_stage_handled_gracefully(self):
        photo = PhotoEvidenceInput(evidenceRef="p-unk", claimedStage="UNKNOWN_STAGE")
        res = evaluate_visual_evidence([photo], financials=self.default_fin)
        self.assertIsNone(res.trackBStageDiscrepancyScore)
        finding_cats = [f.category for f in res.findings]
        self.assertIn("STAGE_INFORMATION_UNAVAILABLE", finding_cats)

    # 6. Duplicate perceptual hash detection
    def test_20_intra_submission_exact_phash_equality_hamming_zero(self):
        p1 = PhotoEvidenceInput(evidenceRef="p1", claimedStage="FOUNDATION", pHash="3d475f157eaec0da")
        p2 = PhotoEvidenceInput(evidenceRef="p2", claimedStage="FOUNDATION", pHash="3d475f157eaec0da")
        res = evaluate_visual_evidence([p1, p2], financials=self.default_fin)
        self.assertEqual(res.trackAMetadataDiscrepancyScore, 50.0)
        finding_cats = [f.category for f in res.findings]
        self.assertIn("POTENTIAL_IMAGE_REUSE_CANDIDATE", finding_cats)

    def test_21_intra_submission_near_similarity_phash_hamming_le_10(self):
        # 1 bit difference: ...0da vs ...0db
        h1 = "3d475f157eaec0da"
        h2 = "3d475f157eaec0db"
        self.assertEqual(hamming_distance(h1, h2), 1)
        p1 = PhotoEvidenceInput(evidenceRef="p1", claimedStage="FOUNDATION", pHash=h1)
        p2 = PhotoEvidenceInput(evidenceRef="p2", claimedStage="FOUNDATION", pHash=h2)
        res = evaluate_visual_evidence([p1, p2], financials=self.default_fin)
        self.assertEqual(res.trackAMetadataDiscrepancyScore, 35.0)

    def test_22_intra_submission_distinct_phash_hamming_gt_10(self):
        h1 = "3d475f157eaec0da"
        h2 = "cea7997ea37aa434"
        dist = hamming_distance(h1, h2)
        self.assertGreater(dist, 10)
        p1 = PhotoEvidenceInput(evidenceRef="p1", claimedStage="FOUNDATION", pHash=h1)
        p2 = PhotoEvidenceInput(evidenceRef="p2", claimedStage="FOUNDATION", pHash=h2)
        res = evaluate_visual_evidence([p1, p2], financials=self.default_fin)
        self.assertEqual(res.trackAMetadataDiscrepancyScore, 0.0)

    def test_23_historical_cross_project_phash_collision(self):
        p1 = PhotoEvidenceInput(evidenceRef="p1", claimedStage="FOUNDATION", pHash="3d475f157eaec0da")
        hist = [
            HistoricalPhotoRecordInput(
                candidateProjectId="proj-hist-99",
                workCode="MPLADS-2022-VNS-0099",
                evidenceRef="ev-hist-99",
                pHash="3d475f157eaec0da",
            )
        ]
        res = evaluate_visual_evidence([p1], financials=self.default_fin, historical_photos=hist)
        self.assertEqual(res.trackAMetadataDiscrepancyScore, 50.0)
        self.assertIn("proj-hist-99", res.supportingProjectRefs)

    def test_24_missing_comparison_history_reported_as_unavailable(self):
        p1 = PhotoEvidenceInput(evidenceRef="p1", claimedStage="FOUNDATION", pHash="3d475f157eaec0da")
        res = evaluate_visual_evidence([p1], financials=self.default_fin, historical_photos=[])
        self.assertIn("Historical cross-project comparison unavailable", res.observedValues["historicalComparisonStatus"])

    def test_25_malformed_phash_handled_safely(self):
        self.assertFalse(is_valid_phash("not-a-hash"))
        self.assertFalse(is_valid_phash("123"))  # too short
        self.assertIsNone(hamming_distance("invalid", "3d475f157eaec0da"))

    # 7. Confidence limits and scoring behavior
    def test_26_confidence_limits_and_calibration(self):
        # Single photo with GPS & stage -> capped at 0.55
        p1 = PhotoEvidenceInput(
            evidenceRef="p1",
            claimedStage="FOUNDATION",
            exif=ExifMetadataInput(latitude=25.3000, longitude=82.9000, captureTimestamp=datetime(2024, 5, 1, tzinfo=timezone.utc)),
        )
        res1 = evaluate_visual_evidence([p1], self.default_pm, self.default_fin, self.default_tl)
        self.assertEqual(res1.confidence, 0.55)

        # Multi photo with GPS & stage -> capped at 0.70
        p2 = PhotoEvidenceInput(
            evidenceRef="p2",
            claimedStage="FOUNDATION",
            exif=ExifMetadataInput(latitude=25.3001, longitude=82.9001, captureTimestamp=datetime(2024, 5, 1, tzinfo=timezone.utc)),
        )
        res2 = evaluate_visual_evidence([p1, p2], self.default_pm, self.default_fin, self.default_tl)
        self.assertEqual(res2.confidence, 0.70)

    def test_27_missing_track_score_behavior(self):
        # Stage only (EXIF stripped)
        p1 = PhotoEvidenceInput(evidenceRef="p1", claimedStage="SUPERSTRUCTURE", exif=None)
        fin = FinancialsInput(sanctionedAmount=1000000.0, claimedMilestonePct=85.0)  # 30 pts deficit
        res = evaluate_visual_evidence([p1], financials=fin)
        self.assertEqual(res.status, "EVALUATED")
        self.assertEqual(res.trackBStageDiscrepancyScore, 30.0)
        self.assertEqual(res.score, 30.0)

    # 8. Orchestrator integration and non-regression on synthetic fixtures
    def test_28_orchestrator_triangulation_and_risk_drivers(self):
        req = ProjectAssessmentRequest(
            assessmentContext=AssessmentContext(
                projectId="8b9e67d2-45e1-4cfa-81a2-3f5f3e2b109a",
                workCode="MPLADS-VIS-TEST",
                modelVersion="2.0.0-slice7",
            ),
            projectMaster=self.default_pm,
            financials=FinancialsInput(sanctionedAmount=1000000.0, cumulativeExpenditure=950000.0, claimedMilestonePct=95.0),
            photoEvidence=[
                PhotoEvidenceInput(
                    evidenceRef="photo-deficit",
                    claimedStage="FOUNDATION",  # Critical deficit
                    pHash="3d475f157eaec0da",
                    exif=ExifMetadataInput(latitude=25.3000, longitude=82.9000, captureTimestamp=datetime(2024, 5, 1, tzinfo=timezone.utc)),
                )
            ],
            timeline=self.default_tl,
        )
        resp = run_assessment(req)
        self.assertEqual(resp.engineResults.visualEvidence.status, "EVALUATED")
        self.assertFalse(resp.crossEvidenceTriangulation.isVisualStageConsistent)
        self.assertTrue(resp.crossEvidenceTriangulation.isGeotagWithinTolerance)
        drivers = [d.factor for d in resp.explainability.primaryRiskDrivers]
        self.assertIn("Reported Construction Stage Deficit vs. Milestone Progress", drivers)

    def test_29_non_regression_all_five_synthetic_fixtures(self):
        with open(FIXTURES_PATH, "r", encoding="utf-8") as f:
            fixtures = json.load(f)

        for fix in fixtures:
            req = _build_request_from_fixture(fix)
            res = evaluate_visual_evidence(
                photos=req.photoEvidence,
                project_master=req.projectMaster,
                financials=req.financials,
                timeline=req.timeline,
            )
            self.assertEqual(res.status, "EVALUATED")
            self.assertEqual(res.score, 0.0)
            self.assertEqual(res.findingCategory, "STAGE_PROGRESS_ALIGNED")
            self.assertEqual(res.trackAMetadataDiscrepancyScore, 0.0)
            self.assertEqual(res.trackBStageDiscrepancyScore, 0.0)


if __name__ == "__main__":
    unittest.main()
