import json
import math
import sys
import unittest
from datetime import date
from pathlib import Path
from unittest.mock import MagicMock, patch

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

from app.engines.cost_anomaly import evaluate_cost_anomaly
from app.engines.delay_prediction import evaluate_delay_risk
from app.engines.orchestrator import run_assessment
from app.schemas.assessment import (
    AssessmentContext,
    Coordinates,
    CostAnalysisItemInput,
    DelayFinding,
    DelayPredictionEngineResult,
    DuplicateCandidateProjectInput,
    EngineResult,
    FinancialsInput,
    PeerGroupStatisticsInput,
    PhotoEvidenceInput,
    ProjectAssessmentRequest,
    ProjectMasterInput,
    ReportedContractorRecordInput,
    TimelineInput,
)

FIXTURES_PATH = Path(__file__).resolve().parent.parent.parent / "synthetic-data" / "fixtures" / "assessment_requests.json"


def _build_request_from_fixture(fix: dict) -> ProjectAssessmentRequest:
    """Helper to convert fixture dict into strongly-typed model objects for test autonomy."""
    cost_items = []
    for cdata in fix.get("costAnalysisItems", []):
        pg_data = cdata.get("peerGroupStatistics")
        pg = PeerGroupStatisticsInput(**pg_data) if pg_data else None
        item = CostAnalysisItemInput(
            evidenceRef=cdata["evidenceRef"],
            sorItemCode=cdata["sorItemCode"],
            normalizedDescription=cdata["normalizedDescription"],
            specificationGrade=cdata.get("specificationGrade"),
            sorEditionYear=cdata.get("sorEditionYear"),
            quantity=cdata["quantity"],
            unitOfMeasure=cdata["unitOfMeasure"],
            claimedRate=cdata["claimedRate"],
            region=cdata["region"],
            peerGroupStatistics=pg,
        )
        cost_items.append(item)

    cand_list = []
    for cand in fix.get("duplicateCandidateProjects", []):
        cand_coords = Coordinates(**cand["coordinates"]) if cand.get("coordinates") else None
        cand_list.append(
            DuplicateCandidateProjectInput(
                candidateProjectId=cand["candidateProjectId"],
                workCode=cand["workCode"],
                title=cand["title"],
                description=cand.get("description"),
                workCategory=cand["workCategory"],
                coordinates=cand_coords,
                sanctionYear=cand.get("sanctionYear"),
                evidenceRefs=cand.get("evidenceRefs", []),
            )
        )

    photos_list = []
    for p in fix.get("photoEvidence", []):
        photos_list.append(
            PhotoEvidenceInput(
                evidenceRef=p["evidenceRef"],
                claimedStage=p["claimedStage"],
                pHash=p.get("pHash"),
                exif=None,
                secureStreamToken=p.get("secureStreamToken"),
            )
        )

    coords_data = fix["projectMaster"].get("coordinates")
    coords = Coordinates(**coords_data) if coords_data else None

    return ProjectAssessmentRequest(
        assessmentContext=AssessmentContext(**fix["assessmentContext"]),
        projectMaster=ProjectMasterInput(
            title=fix["projectMaster"]["title"],
            description=fix["projectMaster"].get("description"),
            workCategory=fix["projectMaster"]["workCategory"],
            district=fix["projectMaster"]["district"],
            state=fix["projectMaster"]["state"],
            coordinates=coords,
        ),
        financials=FinancialsInput(**fix["financials"]),
        costAnalysisItems=cost_items,
        duplicateCandidateProjects=cand_list,
        timeline=TimelineInput(**fix["timeline"]) if fix.get("timeline") else None,
        reportedContractorRecord=ReportedContractorRecordInput(**fix["reportedContractorRecord"]) if fix.get("reportedContractorRecord") else None,
        photoEvidence=photos_list,
    )


class TestDelayPredictionEngine(unittest.TestCase):

    def setUp(self):
        self.default_timeline = TimelineInput(
            sanctionDate=date(2024, 1, 1),
            stipulatedCompletionDate=date(2024, 10, 1),
            evaluationDate=date(2024, 6, 1),
            daysElapsed=152,
            totalAllocatedDays=274,
        )
        self.default_financials = FinancialsInput(
            sanctionedAmount=1000000.0,
            cumulativeExpenditure=500000.0,
            latestBillClaimedAmount=200000.0,
            claimedMilestonePct=55.0,
        )
        self.default_contractor = ReportedContractorRecordInput(
            contractorRef="ven-rec-1001",
            reportedActiveConcurrentProjects=3,
            historicalAverageDelayDays=10.0,
            recordedDefectNotices=0,
        )

    # -----------------------------------------------------------------------
    # 1. Valid On-Schedule Project
    # -----------------------------------------------------------------------
    def test_01_valid_on_schedule_project(self):
        """Test on-schedule project where progress keeps pace with elapsed duration."""
        res = evaluate_delay_risk(self.default_timeline, self.default_contractor, self.default_financials)

        self.assertEqual(res.status, "EVALUATED")
        self.assertIsNotNone(res.score)
        self.assertGreaterEqual(res.score, 0.0)
        self.assertLessEqual(res.score, 25.0)
        self.assertEqual(res.findingCategory, "ON_SCHEDULE")
        self.assertIn("ven-rec-1001", res.supportingRecordRefs)
        self.assertEqual(len(res.findings), 1)
        self.assertIn("consistent with stipulated contract timeline", res.humanVerificationRecommendation)

    # -----------------------------------------------------------------------
    # 2. Completed Project On Schedule
    # -----------------------------------------------------------------------
    def test_02_completed_project_on_schedule(self):
        """Test 100% completed project returns minimal baseline score."""
        fin = FinancialsInput(
            sanctionedAmount=1000000.0,
            claimedMilestonePct=100.0,
        )
        res = evaluate_delay_risk(self.default_timeline, self.default_contractor, fin)

        self.assertEqual(res.status, "EVALUATED")
        self.assertEqual(res.score, 5.0)
        self.assertEqual(res.findingCategory, "ON_SCHEDULE")
        self.assertIn("100.0% physical milestone completion", res.explanation)

    # -----------------------------------------------------------------------
    # 3. Overdue Project (Past stipulated completion date)
    # -----------------------------------------------------------------------
    def test_03_overdue_project_triggers_critical_delay(self):
        """Test project evaluated past stipulated date with incomplete milestone is CRITICAL_DELAY_OVERDUE."""
        overdue_tl = TimelineInput(
            sanctionDate=date(2024, 1, 1),
            stipulatedCompletionDate=date(2024, 6, 1),  # Allocated: 152 days
            evaluationDate=date(2024, 8, 1),            # Overdue by 61 days!
        )
        fin = FinancialsInput(
            sanctionedAmount=1000000.0,
            claimedMilestonePct=60.0,
        )
        res = evaluate_delay_risk(overdue_tl, self.default_contractor, fin)

        self.assertEqual(res.status, "EVALUATED")
        self.assertEqual(res.findingCategory, "CRITICAL_DELAY_OVERDUE")
        self.assertGreaterEqual(res.score, 70.0)
        self.assertLessEqual(res.score, 95.0)
        self.assertIn("overdue by 61 days", res.explanation)
        self.assertEqual(res.observedValues["overdueDays"], 61)
        self.assertIn("formal time extension", res.humanVerificationRecommendation)

    # -----------------------------------------------------------------------
    # 4. Schedule Slippage Risk (Severe milestone lag)
    # -----------------------------------------------------------------------
    def test_04_schedule_slippage_risk(self):
        """Test project with 85% elapsed duration but only 35% progress triggers SCHEDULE_SLIPPAGE_RISK."""
        tl = TimelineInput(
            sanctionDate=date(2024, 1, 1),
            stipulatedCompletionDate=date(2024, 10, 1),
            evaluationDate=date(2024, 8, 20),  # ~85% elapsed
        )
        fin = FinancialsInput(
            sanctionedAmount=1000000.0,
            claimedMilestonePct=35.0,          # 50% gap!
        )
        res = evaluate_delay_risk(tl, self.default_contractor, fin)

        self.assertEqual(res.status, "EVALUATED")
        self.assertEqual(res.findingCategory, "SCHEDULE_SLIPPAGE_RISK")
        self.assertGreaterEqual(res.score, 50.0)
        self.assertIn("critical slippage risk", res.humanVerificationRecommendation)

    # -----------------------------------------------------------------------
    # 5. Moderate Schedule Risk
    # -----------------------------------------------------------------------
    def test_05_moderate_schedule_risk(self):
        """Test project with moderate milestone lag triggers MODERATE_SCHEDULE_RISK."""
        tl = TimelineInput(
            sanctionDate=date(2024, 1, 1),
            stipulatedCompletionDate=date(2024, 10, 1),
            evaluationDate=date(2024, 7, 1),  # ~66% elapsed
        )
        fin = FinancialsInput(
            sanctionedAmount=1000000.0,
            claimedMilestonePct=45.0,          # ~21% gap
        )
        res = evaluate_delay_risk(tl, self.default_contractor, fin)

        self.assertEqual(res.status, "EVALUATED")
        self.assertEqual(res.findingCategory, "MODERATE_SCHEDULE_RISK")
        self.assertGreaterEqual(res.score, 25.0)
        self.assertLess(res.score, 55.0)

    # -----------------------------------------------------------------------
    # 6. Missing Schedule Fields (timeline is None)
    # -----------------------------------------------------------------------
    def test_06_missing_schedule_fields_timeline_none(self):
        """Test timeline=None returns INSUFFICIENT_DATA and preserves contractorRef."""
        res = evaluate_delay_risk(None, self.default_contractor, self.default_financials)

        self.assertEqual(res.status, "INSUFFICIENT_DATA")
        self.assertIsNone(res.score)
        self.assertIsNone(res.confidence)
        self.assertEqual(res.findingCategory, "INSUFFICIENT_SCHEDULE_DATA")
        self.assertIn("ven-rec-1001", res.supportingRecordRefs)

    # -----------------------------------------------------------------------
    # 7. Missing Sanction or Stipulated Dates
    # -----------------------------------------------------------------------
    def test_07_missing_sanction_or_stipulated_date(self):
        """Test missing individual dates returns INSUFFICIENT_DATA."""
        tl_no_sanction = TimelineInput(
            sanctionDate=None,
            stipulatedCompletionDate=date(2024, 10, 1),
        )
        res = evaluate_delay_risk(tl_no_sanction, self.default_contractor)
        self.assertEqual(res.status, "INSUFFICIENT_DATA")
        self.assertEqual(res.findingCategory, "INSUFFICIENT_SCHEDULE_DATA")

        tl_no_completion = TimelineInput(
            sanctionDate=date(2024, 1, 1),
            stipulatedCompletionDate=None,
        )
        res2 = evaluate_delay_risk(tl_no_completion, self.default_contractor)
        self.assertEqual(res2.status, "INSUFFICIENT_DATA")
        self.assertEqual(res2.findingCategory, "INSUFFICIENT_SCHEDULE_DATA")

    # -----------------------------------------------------------------------
    # 8. Missing Actual Progress (Rule 3)
    # -----------------------------------------------------------------------
    def test_08_missing_actual_progress_does_not_assume_delay(self):
        """Rule 3: Missing progress update alone must not be treated as proof of delay."""
        res = evaluate_delay_risk(self.default_timeline, self.default_contractor, financials=None)

        self.assertEqual(res.status, "EVALUATED")
        self.assertIsNotNone(res.score)
        self.assertEqual(res.findingCategory, "ON_SCHEDULE")
        self.assertLessEqual(res.score, 30.0)
        self.assertEqual(res.confidence, 0.55)
        self.assertIn("Progress updates not yet recorded", res.explanation)

    # -----------------------------------------------------------------------
    # 9. Invalid Date Values (Unparseable Strings)
    # -----------------------------------------------------------------------
    def test_09_invalid_date_values(self):
        """Test unparseable date strings safely return INSUFFICIENT_DATA."""
        tl = TimelineInput(
            sanctionDate="not-a-real-date",
            stipulatedCompletionDate=date(2024, 10, 1),
        )
        res = evaluate_delay_risk(tl, self.default_contractor)
        self.assertEqual(res.status, "INSUFFICIENT_DATA")
        self.assertEqual(res.findingCategory, "INSUFFICIENT_SCHEDULE_DATA")

    # -----------------------------------------------------------------------
    # 10. Contradictory Dates: Stipulated Completion Precedes Sanction
    # -----------------------------------------------------------------------
    def test_10_contradictory_dates_completion_before_sanction(self):
        """Test completion before sanction returns controlled INVALID_DATE_SEQUENCE finding."""
        tl = TimelineInput(
            sanctionDate=date(2024, 10, 1),
            stipulatedCompletionDate=date(2024, 1, 1),
            evaluationDate=date(2024, 5, 1),
        )
        res = evaluate_delay_risk(tl, self.default_contractor)

        self.assertEqual(res.status, "INSUFFICIENT_DATA")
        self.assertEqual(res.findingCategory, "INVALID_DATE_SEQUENCE")
        self.assertIn("precedes sanction date", res.explanation)
        self.assertEqual(len(res.findings), 1)
        self.assertEqual(res.findings[0].category, "INVALID_DATE_SEQUENCE")

    # -----------------------------------------------------------------------
    # 11. Contradictory Dates: Evaluation Date Precedes Sanction
    # -----------------------------------------------------------------------
    def test_11_contradictory_dates_evaluation_before_sanction(self):
        """Test evaluation before sanction returns controlled INVALID_DATE_SEQUENCE finding."""
        tl = TimelineInput(
            sanctionDate=date(2024, 6, 1),
            stipulatedCompletionDate=date(2024, 12, 1),
            evaluationDate=date(2024, 1, 1),
        )
        res = evaluate_delay_risk(tl, self.default_contractor)

        self.assertEqual(res.status, "INSUFFICIENT_DATA")
        self.assertEqual(res.findingCategory, "INVALID_DATE_SEQUENCE")
        self.assertIn("precedes project sanction date", res.explanation)

    # -----------------------------------------------------------------------
    # 12. Boundary Condition: Zero Allocated Days
    # -----------------------------------------------------------------------
    def test_12_boundary_zero_allocated_days(self):
        """Test same sanction and completion date returns controlled finding."""
        tl = TimelineInput(
            sanctionDate=date(2024, 6, 1),
            stipulatedCompletionDate=date(2024, 6, 1),
            evaluationDate=date(2024, 6, 1),
        )
        res = evaluate_delay_risk(tl, self.default_contractor)

        self.assertEqual(res.status, "INSUFFICIENT_DATA")
        self.assertEqual(res.findingCategory, "INVALID_DATE_SEQUENCE")

    # -----------------------------------------------------------------------
    # 13. Contractor Workload & History Modifiers
    # -----------------------------------------------------------------------
    def test_13_contractor_workload_and_delay_modifiers(self):
        """Test contractor with 9 active projects, 45 delay days, 2 defects increases risk score."""
        heavy_contractor = ReportedContractorRecordInput(
            contractorRef="ven-rec-heavy",
            reportedActiveConcurrentProjects=9,
            historicalAverageDelayDays=45.0,
            recordedDefectNotices=2,
        )
        res_light = evaluate_delay_risk(self.default_timeline, self.default_contractor, self.default_financials)
        res_heavy = evaluate_delay_risk(self.default_timeline, heavy_contractor, self.default_financials)

        self.assertEqual(res_heavy.status, "EVALUATED")
        self.assertGreater(res_heavy.score, res_light.score)
        self.assertIn("ven-rec-heavy", res_heavy.supportingRecordRefs)
        self.assertIn("9 active concurrent projects", res_heavy.explanation)

    # -----------------------------------------------------------------------
    # 14. Deterministic Repeated Execution
    # -----------------------------------------------------------------------
    def test_14_deterministic_repeated_execution(self):
        """Test evaluate_delay_risk produces identical output across 10 identical runs."""
        scores = []
        for _ in range(10):
            res = evaluate_delay_risk(self.default_timeline, self.default_contractor, self.default_financials)
            scores.append(res.score)

        self.assertEqual(len(set(scores)), 1)
        self.assertEqual(scores[0], scores[-1])

    # -----------------------------------------------------------------------
    # 15. Score Bounds and Non-Finite Input Hardening
    # -----------------------------------------------------------------------
    def test_15_score_bounds_and_non_finite_hardening(self):
        """Test NaN, +Inf, -Inf on contractor or timeline inputs are safely rejected or clamped."""
        bad_contractor = ReportedContractorRecordInput(
            contractorRef="ven-rec-nan",
            reportedActiveConcurrentProjects=float("nan"),
            historicalAverageDelayDays=float("inf"),
            recordedDefectNotices=-99,
        )
        bad_tl = TimelineInput(
            sanctionDate=date(2024, 1, 1),
            stipulatedCompletionDate=date(2024, 10, 1),
            daysElapsed=float("nan"),
            totalAllocatedDays=float("inf"),
        )
        bad_fin = FinancialsInput(
            sanctionedAmount=1000000.0,
            claimedMilestonePct=float("nan"),
        )
        res = evaluate_delay_risk(bad_tl, bad_contractor, bad_fin)

        self.assertEqual(res.status, "EVALUATED")
        self.assertIsNotNone(res.score)
        self.assertTrue(math.isfinite(res.score))
        self.assertGreaterEqual(res.score, 0.0)
        self.assertLessEqual(res.score, 100.0)

    # -----------------------------------------------------------------------
    # 16. Evaluation Across All 5 Synthetic Fixtures
    # -----------------------------------------------------------------------
    def test_16_all_five_synthetic_fixtures(self):
        """Test Delay Prediction on all 5 frozen synthetic fixtures."""
        with open(FIXTURES_PATH, "r", encoding="utf-8") as f:
            fixtures = json.load(f)

        self.assertEqual(len(fixtures), 5)

        expected_categories = {
            "MPLADS-2024-VNS-001": "MODERATE_SCHEDULE_RISK",  # 93.4% elapsed, 80% done, heavy contractor (9 projects)
            "MPLADS-2024-VNS-002": "CRITICAL_DELAY_OVERDUE",   # Overdue by 31 days with 50% progress
            "MPLADS-2024-VNS-003": "CRITICAL_DELAY_OVERDUE",   # Overdue by 46 days with 90% progress
            "MPLADS-2024-VNS-004": "SCHEDULE_SLIPPAGE_RISK",   # 84.8% elapsed, 50% done (34.8% gap)
            "MPLADS-2024-VNS-005": "ON_SCHEDULE",              # 100% completed project
        }

        for fix in fixtures:
            wc = fix["assessmentContext"]["workCode"]
            tl = TimelineInput(**fix["timeline"]) if fix.get("timeline") else None
            con = ReportedContractorRecordInput(**fix["reportedContractorRecord"]) if fix.get("reportedContractorRecord") else None
            fin = FinancialsInput(**fix["financials"]) if fix.get("financials") else None

            res = evaluate_delay_risk(tl, con, fin)

            self.assertEqual(res.status, "EVALUATED", f"Failed for {wc}")
            self.assertIsNotNone(res.score, f"Null score for {wc}")
            self.assertGreaterEqual(res.score, 0.0)
            self.assertLessEqual(res.score, 100.0)
            self.assertEqual(res.findingCategory, expected_categories[wc], f"Mismatch for {wc}")

    # -----------------------------------------------------------------------
    # 17. Engine 1 Regression Behavior
    # -----------------------------------------------------------------------
    def test_17_engine_1_regression_behavior(self):
        """Verify Engine 1 Cost Anomaly evaluation remains bit-for-bit unchanged."""
        with open(FIXTURES_PATH, "r", encoding="utf-8") as f:
            fixtures = json.load(f)

        req = _build_request_from_fixture(fixtures[0])
        cost_res = evaluate_cost_anomaly(req.costAnalysisItems, req.projectMaster, req.financials)

        self.assertEqual(cost_res.status, "EVALUATED")
        self.assertEqual(cost_res.score, 62.0)
        self.assertEqual(cost_res.findingCategory, "ELEVATED_UNIT_RATE")
        self.assertEqual(cost_res.confidence, 0.94)

    # -----------------------------------------------------------------------
    # 18. Orchestrator Behavior When Engine 2 Has Insufficient Data
    # -----------------------------------------------------------------------
    def test_18_orchestrator_behavior_when_engine_2_has_insufficient_data(self):
        """Verify orchestrator runs cleanly when timeline is None (Engine 2 INSUFFICIENT_DATA)."""
        with open(FIXTURES_PATH, "r", encoding="utf-8") as f:
            fixtures = json.load(f)

        req = _build_request_from_fixture(fixtures[0])
        req.timeline = None  # Force Engine 2 to INSUFFICIENT_DATA

        with patch("app.engines.orchestrator.evaluate_progress_spend_divergence", return_value=EngineResult(status="UNAVAILABLE")), \
             patch("app.engines.orchestrator.evaluate_duplicate_risk", return_value=EngineResult(status="UNAVAILABLE")), \
             patch("app.engines.orchestrator.evaluate_visual_evidence", return_value=EngineResult(status="UNAVAILABLE")):
            response = run_assessment(req)

        # Engine 1 evaluated (score 62.0, w=0.20)
        self.assertEqual(response.engineResults.costAnomaly.status, "EVALUATED")
        self.assertEqual(response.engineResults.costAnomaly.score, 62.0)

        # Engine 2 INSUFFICIENT_DATA
        self.assertEqual(response.engineResults.delayRisk.status, "INSUFFICIENT_DATA")
        self.assertIsNone(response.engineResults.delayRisk.score)

        # Orchestrator completeness: Evaluated (w=0.20) / Evaluable (0.20 + 0.15 = 0.35) ≈ 0.5714
        expected_completeness = round(0.20 / 0.35, 4)
        self.assertEqual(response.assessmentSummary.dataCompletenessIndex, expected_completeness)
        self.assertEqual(response.assessmentSummary.verificationPriorityScore, 62.0)

    # -----------------------------------------------------------------------
    # 19. Orchestrator Combined Evaluation
    # -----------------------------------------------------------------------
    def test_19_orchestrator_combined_evaluation_both_engines(self):
        """Verify orchestrator combines Engine 1 (Cost) and Engine 2 (Delay) correctly."""
        with open(FIXTURES_PATH, "r", encoding="utf-8") as f:
            fixtures = json.load(f)

        req = _build_request_from_fixture(fixtures[0])
        with patch("app.engines.orchestrator.evaluate_progress_spend_divergence", return_value=EngineResult(status="UNAVAILABLE")), \
             patch("app.engines.orchestrator.evaluate_duplicate_risk", return_value=EngineResult(status="UNAVAILABLE")), \
             patch("app.engines.orchestrator.evaluate_visual_evidence", return_value=EngineResult(status="UNAVAILABLE")):
            response = run_assessment(req)

        cost_score = response.engineResults.costAnomaly.score
        delay_score = response.engineResults.delayRisk.score

        self.assertEqual(response.engineResults.costAnomaly.status, "EVALUATED")
        self.assertEqual(response.engineResults.delayRisk.status, "EVALUATED")
        self.assertEqual(cost_score, 62.0)
        self.assertIsNotNone(delay_score)

        # Weights: Cost = 0.20, Delay = 0.15. Total evaluated weight = 0.35.
        expected_score = round(((0.20 * cost_score) + (0.15 * delay_score)) / 0.35, 2)
        self.assertEqual(response.assessmentSummary.verificationPriorityScore, expected_score)

        # Primary risk drivers include Engine 1 driver
        driver_factors = [d.factor for d in response.explainability.primaryRiskDrivers]
        self.assertIn("Unit Rate Elevation", driver_factors)

        # Checkpoints include recommendations
        self.assertGreaterEqual(len(response.explainability.suggestedFieldCheckpoints), 1)


if __name__ == "__main__":
    unittest.main()
