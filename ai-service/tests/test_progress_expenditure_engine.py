import json
import math
import sys
import unittest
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
from app.engines.progress_expenditure import evaluate_progress_spend_divergence
from app.engines.orchestrator import run_assessment
from app.schemas.assessment import (
    AssessmentContext,
    Coordinates,
    CostAnalysisItemInput,
    DuplicateCandidateProjectInput,
    EngineResult,
    FinancialsInput,
    PeerGroupStatisticsInput,
    PhotoEvidenceInput,
    ProgressExpenditureFinding,
    ProgressExpenditureEngineResult,
    ProjectAssessmentRequest,
    ProjectMasterInput,
    ReportedContractorRecordInput,
    TimelineInput,
)

FIXTURES_PATH = Path(__file__).resolve().parent.parent.parent / "synthetic-data" / "fixtures" / "assessment_requests.json"


def _build_request_from_fixture(fix: dict) -> ProjectAssessmentRequest:
    """Helper to construct strongly typed ProjectAssessmentRequest from fixture dictionary."""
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


class TestProgressExpenditureEngine(unittest.TestCase):

    def setUp(self):
        self.default_financials = FinancialsInput(
            sanctionedAmount=1000000.0,
            cumulativeExpenditure=500000.0,
            latestBillClaimedAmount=250000.0,
            claimedMilestonePct=50.0,
        )
        self.default_item = CostAnalysisItemInput(
            evidenceRef="ev-mb-item-1",
            sorItemCode="PWD-CC-01",
            normalizedDescription="Cement Concrete M20",
            quantity=100.0,
            unitOfMeasure="cum",
            claimedRate=2500.0,
            region="Varanasi_Plain",
        )

    # -----------------------------------------------------------------------
    # 1. Consistent Progress and Financial Evidence
    # -----------------------------------------------------------------------
    def test_01_consistent_progress_and_expenditure(self):
        """Test project with 50% spend and 50% physical progress returns PROGRESS_SPEND_ALIGNED."""
        res = evaluate_progress_spend_divergence(self.default_financials, [self.default_item])

        self.assertEqual(res.status, "EVALUATED")
        self.assertEqual(res.findingCategory, "PROGRESS_SPEND_ALIGNED")
        self.assertEqual(res.divergenceIndex, 0.0)
        self.assertLessEqual(res.score, 10.0)
        self.assertIn("Reported disbursements and claimed milestone are synchronized", res.humanVerificationRecommendation)
        self.assertEqual(res.supportingEvidenceRefs, ["ev-mb-item-1"])

    # -----------------------------------------------------------------------
    # 2. Material Mismatch: High Expenditure with Low Physical Progress
    # -----------------------------------------------------------------------
    def test_02_high_expenditure_with_low_progress(self):
        """Test project with 80% expenditure but only 30% progress triggers EXPENDITURE_LEADS_PROGRESS."""
        fin = FinancialsInput(
            sanctionedAmount=1000000.0,
            cumulativeExpenditure=800000.0,  # 80%
            latestBillClaimedAmount=200000.0,
            claimedMilestonePct=30.0,         # 30% (gap = +50%)
        )
        res = evaluate_progress_spend_divergence(fin, [self.default_item])

        self.assertEqual(res.status, "EVALUATED")
        self.assertEqual(res.findingCategory, "EXPENDITURE_LEADS_PROGRESS")
        self.assertEqual(res.divergenceIndex, 0.50)
        self.assertGreaterEqual(res.score, 50.0)
        self.assertLessEqual(res.score, 85.0)
        self.assertIn("Reported expenditure leads reported physical milestone claim", res.explanation)

    # -----------------------------------------------------------------------
    # 3. Material Mismatch: Low Expenditure with High Physical Progress
    # -----------------------------------------------------------------------
    def test_03_low_expenditure_with_high_progress(self):
        """Test project with 85% progress but only 25% expenditure triggers PROGRESS_LEADS_EXPENDITURE."""
        fin = FinancialsInput(
            sanctionedAmount=1000000.0,
            cumulativeExpenditure=250000.0,  # 25%
            latestBillClaimedAmount=100000.0,
            claimedMilestonePct=85.0,         # 85% (gap = -60%)
        )
        res = evaluate_progress_spend_divergence(fin, [self.default_item])

        self.assertEqual(res.status, "EVALUATED")
        self.assertEqual(res.findingCategory, "PROGRESS_LEADS_EXPENDITURE")
        self.assertEqual(res.divergenceIndex, -0.60)
        self.assertGreaterEqual(res.score, 20.0)
        self.assertLessEqual(res.score, 45.0)
        self.assertIn("Reported physical progress claim leads recorded disbursements", res.explanation)

    # -----------------------------------------------------------------------
    # 4. Measurement Book Value Exceeds Sanction
    # -----------------------------------------------------------------------
    def test_04_mb_value_exceeds_sanction(self):
        """Test when MB entries exceed project sanction budget, triggers MB_EXCEEDS_SANCTION."""
        oversized_item = CostAnalysisItemInput(
            evidenceRef="ev-mb-oversized",
            sorItemCode="PWD-CC-BIG",
            normalizedDescription="Massive concrete outlay",
            quantity=500.0,
            unitOfMeasure="cum",
            claimedRate=3000.0,  # 500 * 3000 = 1,500,000 > 1,000,000 sanction!
            region="Varanasi_Plain",
        )
        res = evaluate_progress_spend_divergence(self.default_financials, [oversized_item])

        self.assertEqual(res.status, "EVALUATED")
        self.assertEqual(res.findingCategory, "MB_EXCEEDS_SANCTION")
        self.assertGreaterEqual(res.score, 45.0)
        self.assertIn("exceeding total sanctioned outlay", res.explanation)
        self.assertEqual(res.supportingEvidenceRefs, ["ev-mb-oversized"])

    # -----------------------------------------------------------------------
    # 5. Cumulative Expenditure Exceeds Sanction Ceiling
    # -----------------------------------------------------------------------
    def test_05_expenditure_exceeds_sanction_ceiling(self):
        """Test when cumulative expenditure exceeds total sanction outlay."""
        fin = FinancialsInput(
            sanctionedAmount=1000000.0,
            cumulativeExpenditure=1150000.0,  # Overrun by 15%
            latestBillClaimedAmount=150000.0,
            claimedMilestonePct=100.0,
        )
        res = evaluate_progress_spend_divergence(fin, [self.default_item])

        self.assertEqual(res.status, "EVALUATED")
        self.assertEqual(res.findingCategory, "EXPENDITURE_EXCEEDS_SANCTION")
        self.assertGreaterEqual(res.score, 80.0)
        self.assertIn("exceeds total sanctioned project outlay", res.explanation)

    # -----------------------------------------------------------------------
    # 6. Missing Financial Evidence (financials is None)
    # -----------------------------------------------------------------------
    def test_06_missing_financials_returns_insufficient_data(self):
        """Test financials=None safely returns INSUFFICIENT_DATA."""
        res = evaluate_progress_spend_divergence(None, [self.default_item])

        self.assertEqual(res.status, "INSUFFICIENT_DATA")
        self.assertIsNone(res.score)
        self.assertIsNone(res.confidence)
        self.assertEqual(res.findingCategory, "INSUFFICIENT_FINANCIAL_DATA")

    # -----------------------------------------------------------------------
    # 7. Non-Positive Sanction Amount
    # -----------------------------------------------------------------------
    def test_07_zero_or_negative_sanction_amount(self):
        """Test sanctionedAmount <= 0 returns INSUFFICIENT_DATA."""
        fin_zero = FinancialsInput(sanctionedAmount=0.0)
        res_zero = evaluate_progress_spend_divergence(fin_zero, [self.default_item])
        self.assertEqual(res_zero.status, "INSUFFICIENT_DATA")

        fin_neg = FinancialsInput(sanctionedAmount=-500000.0)
        res_neg = evaluate_progress_spend_divergence(fin_neg, [self.default_item])
        self.assertEqual(res_neg.status, "INSUFFICIENT_DATA")

    # -----------------------------------------------------------------------
    # 8. Complete Absence of Execution Records
    # -----------------------------------------------------------------------
    def test_08_empty_records_returns_insufficient_data(self):
        """Test project with 0 expenditure, 0 bill, and empty items returns INSUFFICIENT_DATA."""
        fin_empty = FinancialsInput(
            sanctionedAmount=1000000.0,
            cumulativeExpenditure=0.0,
            latestBillClaimedAmount=0.0,
            claimedMilestonePct=0.0,
        )
        res = evaluate_progress_spend_divergence(fin_empty, items=[])
        self.assertEqual(res.status, "INSUFFICIENT_DATA")
        self.assertEqual(res.findingCategory, "INSUFFICIENT_FINANCIAL_DATA")

    # -----------------------------------------------------------------------
    # 9. Missing Physical Progress (milestone is None)
    # -----------------------------------------------------------------------
    def test_09_missing_physical_progress_evaluates_outlay_restrained(self):
        """Test missing milestone evaluates financial outlay without assuming failure."""
        fin_no_milestone = FinancialsInput(
            sanctionedAmount=1000000.0,
            cumulativeExpenditure=400000.0,
            latestBillClaimedAmount=100000.0,
            claimedMilestonePct=None,
        )
        res = evaluate_progress_spend_divergence(fin_no_milestone, [self.default_item])

        self.assertEqual(res.status, "EVALUATED")
        self.assertIsNotNone(res.score)
        self.assertLessEqual(res.score, 25.0)
        self.assertEqual(res.confidence, 0.40)
        self.assertIn("Physical progress updates not recorded", res.explanation)

    # -----------------------------------------------------------------------
    # 10. Bill Submitted vs Passed Amount (Deductions Handling)
    # -----------------------------------------------------------------------
    def test_10_bill_with_deductions_applied(self):
        """Test bill with passed amount lower than claimed notes statutory deductions."""
        fin = FinancialsInput(
            sanctionedAmount=1000000.0,
            cumulativeExpenditure=500000.0,
            latestBillClaimedAmount=200000.0,
            latestBillPassedAmount=180000.0,  # 20k retention deduction
            latestBillStatus="PASSED",
            claimedMilestonePct=50.0,
        )
        res = evaluate_progress_spend_divergence(fin, [self.default_item])

        self.assertEqual(res.status, "EVALUATED")
        self.assertIn("statutory deductions of ₹20,000.00", res.explanation)
        self.assertEqual(res.observedValues["latestBillPassedAmount"], 180000.0)

    # -----------------------------------------------------------------------
    # 11. Running Bill Claim Exceeds MB Items
    # -----------------------------------------------------------------------
    def test_11_bill_exceeds_mb_measurement_outlay(self):
        """Test running bill claiming more than recorded MB entries notes unmeasured billing."""
        small_mb_item = CostAnalysisItemInput(
            evidenceRef="ev-mb-small",
            sorItemCode="PWD-CC-SMALL",
            normalizedDescription="Small concrete patch",
            quantity=10.0,
            unitOfMeasure="cum",
            claimedRate=2000.0,  # Total MB = 20,000
            region="Varanasi_Plain",
        )
        fin = FinancialsInput(
            sanctionedAmount=1000000.0,
            cumulativeExpenditure=500000.0,
            latestBillClaimedAmount=300000.0,  # Bill claims 300,000 > 20,000 MB!
            claimedMilestonePct=50.0,
        )
        res = evaluate_progress_spend_divergence(fin, [small_mb_item])

        self.assertEqual(res.status, "EVALUATED")
        self.assertIn("exceeds calculated valuation of supplied Measurement Book line items", res.explanation)

    # -----------------------------------------------------------------------
    # 12. Negative Financial Inputs Guard
    # -----------------------------------------------------------------------
    def test_12_negative_financial_inputs_trapped(self):
        """Test negative expenditure or milestone values return controlled finding."""
        fin_neg_exp = FinancialsInput(
            sanctionedAmount=1000000.0,
            cumulativeExpenditure=-10000.0,
        )
        res = evaluate_progress_spend_divergence(fin_neg_exp, [self.default_item])
        self.assertEqual(res.status, "INSUFFICIENT_DATA")
        self.assertEqual(res.findingCategory, "INVALID_NUMERICAL_INPUT")

    # -----------------------------------------------------------------------
    # 13. Non-Finite Numerical Inputs (NaN and Infinity)
    # -----------------------------------------------------------------------
    def test_13_non_finite_inputs_trapped(self):
        """Test NaN and Inf on financials or items are safely rejected."""
        fin_nan = FinancialsInput(
            sanctionedAmount=float("nan"),
            cumulativeExpenditure=500000.0,
        )
        res_nan = evaluate_progress_spend_divergence(fin_nan, [self.default_item])
        self.assertEqual(res_nan.status, "INSUFFICIENT_DATA")

        bad_item = CostAnalysisItemInput(
            evidenceRef="ev-mb-nan",
            sorItemCode="PWD-CC-NAN",
            normalizedDescription="NaN quantity item",
            quantity=float("nan"),
            unitOfMeasure="cum",
            claimedRate=2500.0,
            region="Varanasi_Plain",
        )
        res_bad_item = evaluate_progress_spend_divergence(self.default_financials, [bad_item])
        self.assertEqual(res_bad_item.status, "INSUFFICIENT_DATA")
        self.assertEqual(res_bad_item.findingCategory, "INVALID_NUMERICAL_INPUT")

    # -----------------------------------------------------------------------
    # 14. Boolean Rejection in Numerical Fields
    # -----------------------------------------------------------------------
    def test_14_boolean_in_numerical_field_rejected(self):
        """Test boolean values in numerical fields are rejected and not treated as 0 or 1."""
        fin_bool = FinancialsInput(
            sanctionedAmount=True,  # Boolean!
            cumulativeExpenditure=500000.0,
        )
        res = evaluate_progress_spend_divergence(fin_bool, [self.default_item])
        self.assertEqual(res.status, "INSUFFICIENT_DATA")

    # -----------------------------------------------------------------------
    # 15. Score Bounds and Determinism
    # -----------------------------------------------------------------------
    def test_15_score_bounds_and_determinism(self):
        """Test scores remain bounded in [0.0, 100.0] and produce identical output across 10 runs."""
        scores = []
        for _ in range(10):
            res = evaluate_progress_spend_divergence(self.default_financials, [self.default_item])
            scores.append(res.score)
            self.assertTrue(math.isfinite(res.score))
            self.assertGreaterEqual(res.score, 0.0)
            self.assertLessEqual(res.score, 100.0)

        self.assertEqual(len(set(scores)), 1)

    # -----------------------------------------------------------------------
    # 16. Evaluation Across All 5 Synthetic Fixtures
    # -----------------------------------------------------------------------
    def test_16_all_five_synthetic_fixtures(self):
        """Test Progress-Expenditure evaluation across all 5 frozen synthetic fixtures."""
        with open(FIXTURES_PATH, "r", encoding="utf-8") as f:
            fixtures = json.load(f)

        self.assertEqual(len(fixtures), 5)

        expected_categories = {
            "MPLADS-2024-VNS-001": "MB_EXCEEDS_SANCTION",       # MB total (1.85M) > Sanction (1.50M)
            "MPLADS-2024-VNS-002": "PROGRESS_SPEND_ALIGNED",   # 50% spend, 50% progress, MB within sanction
            "MPLADS-2024-VNS-003": "PROGRESS_SPEND_ALIGNED",   # 90% spend, 90% progress, MB within sanction
            "MPLADS-2024-VNS-004": "PROGRESS_SPEND_ALIGNED",   # 50% spend, 50% progress, MB within sanction
            "MPLADS-2024-VNS-005": "PROGRESS_SPEND_ALIGNED",   # 100% spend, 100% progress, MB within sanction
        }

        for fix in fixtures:
            wc = fix["assessmentContext"]["workCode"]
            fin = FinancialsInput(**fix["financials"])
            items = []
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
                items.append(item)

            res = evaluate_progress_spend_divergence(fin, items)

            self.assertEqual(res.status, "EVALUATED", f"Failed for {wc}")
            self.assertIsNotNone(res.score, f"Null score for {wc}")
            self.assertGreaterEqual(res.score, 0.0)
            self.assertLessEqual(res.score, 100.0)
            self.assertEqual(res.findingCategory, expected_categories[wc], f"Mismatch for {wc}")

    # -----------------------------------------------------------------------
    # 17. Orchestrator Integration: Combined 3-Engine Scoring
    # -----------------------------------------------------------------------
    def test_17_orchestrator_combined_three_engines_scoring(self):
        """Verify orchestrator correctly aggregates Engine 1 (Cost), Engine 2 (Delay), and Engine 3 (Progress-Spend)."""
        with open(FIXTURES_PATH, "r", encoding="utf-8") as f:
            fixtures = json.load(f)

        req = _build_request_from_fixture(fixtures[0])
        with patch("app.engines.orchestrator.evaluate_duplicate_risk", return_value=EngineResult(status="UNAVAILABLE")), \
             patch("app.engines.orchestrator.evaluate_visual_evidence", return_value=EngineResult(status="UNAVAILABLE")):
            response = run_assessment(req)

        cost_res = response.engineResults.costAnomaly
        delay_res = response.engineResults.delayRisk
        prog_res = response.engineResults.progressSpendDivergence

        self.assertEqual(cost_res.status, "EVALUATED")
        self.assertEqual(delay_res.status, "EVALUATED")
        self.assertEqual(prog_res.status, "EVALUATED")

        # Engine weights: Cost = 0.20, Delay = 0.15, Progress = 0.20. Total evaluated = 0.55.
        w_cost, w_delay, w_prog = 0.20, 0.15, 0.20
        total_w = w_cost + w_delay + w_prog
        expected_score = round(
            (w_cost * cost_res.score + w_delay * delay_res.score + w_prog * prog_res.score) / total_w,
            2,
        )
        self.assertEqual(response.assessmentSummary.verificationPriorityScore, expected_score)

        # Cross-evidence triangulation reflects MB sync
        self.assertIsNotNone(response.crossEvidenceTriangulation.isMbExpenditureSynchronized)

        # Checkpoints include progress recommendations
        self.assertGreaterEqual(len(response.explainability.suggestedFieldCheckpoints), 2)

    # -----------------------------------------------------------------------
    # 18. Orchestrator Isolation: Insufficient Engine 3 Does Not Break Other Engines
    # -----------------------------------------------------------------------
    def test_18_orchestrator_isolation_when_engine_3_insufficient(self):
        """Verify orchestrator isolates other engines when Engine 3 has INSUFFICIENT_DATA."""
        with open(FIXTURES_PATH, "r", encoding="utf-8") as f:
            fixtures = json.load(f)

        req = _build_request_from_fixture(fixtures[0])
        req.financials.sanctionedAmount = 0.0  # Forces Engine 3 to INSUFFICIENT_DATA

        with patch("app.engines.orchestrator.evaluate_duplicate_risk", return_value=EngineResult(status="UNAVAILABLE")), \
             patch("app.engines.orchestrator.evaluate_visual_evidence", return_value=EngineResult(status="UNAVAILABLE")):
            response = run_assessment(req)

        # Engine 1 and 2 remain evaluated
        self.assertEqual(response.engineResults.costAnomaly.status, "EVALUATED")
        self.assertEqual(response.engineResults.delayRisk.status, "EVALUATED")

        # Engine 3 INSUFFICIENT_DATA
        self.assertEqual(response.engineResults.progressSpendDivergence.status, "INSUFFICIENT_DATA")
        self.assertIsNone(response.engineResults.progressSpendDivergence.score)

        # Priority score computed from Engines 1 & 2 only
        w_cost, w_delay = 0.20, 0.15
        expected_score = round(
            (w_cost * response.engineResults.costAnomaly.score + w_delay * response.engineResults.delayRisk.score) / (w_cost + w_delay),
            2,
        )
        self.assertEqual(response.assessmentSummary.verificationPriorityScore, expected_score)

    # -----------------------------------------------------------------------
    # 19. Evidence-Safety: Conservative Confidence Calibration
    # -----------------------------------------------------------------------
    def test_19_conservative_confidence_calibration(self):
        """Verify confidence is conservatively calibrated (0.70 / 0.55 / 0.40) reflecting unverified scalar assertions."""
        # Case A: Full scalar inputs present -> confidence capped at 0.70 (not 0.90)
        res_full = evaluate_progress_spend_divergence(self.default_financials, [self.default_item])
        self.assertEqual(res_full.confidence, 0.70)
        self.assertIn("Conservative confidence (0.70)", res_full.confidenceNote)
        self.assertIn("self-reported scalar assertions", res_full.confidenceNote)

        # Case B: Milestone and spend present, MB items empty -> confidence 0.55
        res_no_mb = evaluate_progress_spend_divergence(self.default_financials, [])
        self.assertEqual(res_no_mb.confidence, 0.55)
        self.assertIn("Restrained confidence (0.55)", res_no_mb.confidenceNote)

        # Case C: Milestone absent (financials alone) -> confidence 0.40
        fin_no_ms = FinancialsInput(
            sanctionedAmount=1000000.0,
            cumulativeExpenditure=500000.0,
            claimedMilestonePct=None,
        )
        res_no_ms = evaluate_progress_spend_divergence(fin_no_ms, [self.default_item])
        self.assertEqual(res_no_ms.confidence, 0.40)
        self.assertIn("Low confidence (0.40)", res_no_ms.confidenceNote)

    # -----------------------------------------------------------------------
    # 20. Evidence-Safety: Missing Bill-to-MB Linkage Disclosed
    # -----------------------------------------------------------------------
    def test_20_missing_bill_to_mb_linkage_disclosed_in_limitations(self):
        """Verify limitations and explanations explicitly disclose absence of bill-to-MB item linkage mappings."""
        res = evaluate_progress_spend_divergence(self.default_financials, [self.default_item])
        self.assertEqual(res.status, "EVALUATED")
        self.assertIsNotNone(res.limitations)
        self.assertIn("bill-to-MB line-item linkage mappings (aggregate comparison only", res.limitations)
        self.assertIn("does not confirm prior measurement deductions", res.limitations)

        # Test bill overrun scenario includes specific linkage note
        small_item = CostAnalysisItemInput(
            evidenceRef="ev-mb-small",
            sorItemCode="PWD-CC-SMALL",
            normalizedDescription="Patchwork",
            quantity=5.0,
            unitOfMeasure="cum",
            claimedRate=1000.0,
            region="Varanasi_Plain",
        )
        fin_bill_over = FinancialsInput(
            sanctionedAmount=1000000.0,
            cumulativeExpenditure=500000.0,
            latestBillClaimedAmount=50000.0,  # 50,000 > 5,000 * 1.05
            claimedMilestonePct=50.0,
        )
        res_bill_over = evaluate_progress_spend_divergence(fin_bill_over, [small_item])
        self.assertIn("note: assessment request lacks bill-to-MB item linkage mappings", res_bill_over.explanation)

    # -----------------------------------------------------------------------
    # 21. Evidence-Safety: Reported Expenditure Labeled Without Vouched Payments
    # -----------------------------------------------------------------------
    def test_21_reported_expenditure_and_unverified_voucher_provenance(self):
        """Verify cumulative expenditure is explicitly labeled as reported, not confirmed treasury release."""
        res = evaluate_progress_spend_divergence(self.default_financials, [self.default_item])
        self.assertIn("Reported expenditure", res.explanation)
        self.assertIn("treasury disbursements unconfirmed", res.limitations)
        self.assertIn("unverified, self-reported scalar data", res.limitations)

    # -----------------------------------------------------------------------
    # 22. Evidence-Safety: Claimed Milestone Labeled as Unverified Progress Claim
    # -----------------------------------------------------------------------
    def test_22_claimed_progress_without_independent_inspection(self):
        """Verify physical progress is labeled as a milestone claim and site inspection is recommended."""
        res = evaluate_progress_spend_divergence(self.default_financials, [self.default_item])
        self.assertIn("reported physical milestone claim", res.explanation)
        self.assertIn("recommend routine sample physical inspection", res.humanVerificationRecommendation)
        self.assertIn("independent physical inspection reports (on-site execution unverified)", res.limitations)

    # -----------------------------------------------------------------------
    # 23. Evidence-Safety: Prevention of Unqualified "Verified" Language
    # -----------------------------------------------------------------------
    def test_23_prevention_of_unqualified_verified_language(self):
        """Verify that engine findings, explanations, and recommendations never assert unverified facts as proven."""
        test_cases = [
            (self.default_financials, [self.default_item]),
            (
                FinancialsInput(
                    sanctionedAmount=1000000.0,
                    cumulativeExpenditure=850000.0,
                    claimedMilestonePct=30.0,
                ),
                [self.default_item],
            ),
            (
                FinancialsInput(
                    sanctionedAmount=1000000.0,
                    cumulativeExpenditure=1200000.0,
                    claimedMilestonePct=100.0,
                ),
                [self.default_item],
            ),
        ]

        prohibited_phrases = [
            "verified treasury disbursement",
            "certified site progress",
            "proven actual expenditure",
            "audited measurement book",
            "independently certified work",
        ]

        for fin, items in test_cases:
            res = evaluate_progress_spend_divergence(fin, items)
            combined_text = (
                f"{res.explanation or ''} {res.humanVerificationRecommendation or ''} "
                f"{res.limitations or ''} {res.comparisonBasis or ''}"
            ).lower()
            for phrase in prohibited_phrases:
                self.assertNotIn(phrase, combined_text, f"Found prohibited unqualified phrase: '{phrase}'")

    # -----------------------------------------------------------------------
    # 24. Evidence-Safety: Existing 5-Project Fixtures and Scoring Preservation
    # -----------------------------------------------------------------------
    def test_24_existing_five_project_fixtures_and_scoring_preservation(self):
        """Verify mathematical scores and categories are 100% preserved across all 5 frozen synthetic fixtures."""
        with open(FIXTURES_PATH, "r", encoding="utf-8") as f:
            fixtures = json.load(f)

        expected_engine3_results = {
            "MPLADS-2024-VNS-001": {"category": "MB_EXCEEDS_SANCTION", "score": 64.14, "conf": 0.70},
            "MPLADS-2024-VNS-002": {"category": "PROGRESS_SPEND_ALIGNED", "score": 0.00, "conf": 0.70},
            "MPLADS-2024-VNS-003": {"category": "PROGRESS_SPEND_ALIGNED", "score": 0.00, "conf": 0.70},
            "MPLADS-2024-VNS-004": {"category": "PROGRESS_SPEND_ALIGNED", "score": 15.00, "conf": 0.70},
            "MPLADS-2024-VNS-005": {"category": "PROGRESS_SPEND_ALIGNED", "score": 5.00, "conf": 0.70},
        }

        expected_composite_scores = {
            "MPLADS-2024-VNS-001": 49.40,
            "MPLADS-2024-VNS-002": 20.41,
            "MPLADS-2024-VNS-003": 19.83,
            "MPLADS-2024-VNS-004": 19.78,
            "MPLADS-2024-VNS-005": 6.44,
        }

        for fix in fixtures:
            wc = fix["assessmentContext"]["workCode"]
            req = _build_request_from_fixture(fix)
            e3_res = evaluate_progress_spend_divergence(req.financials, req.costAnalysisItems)
            assessment = run_assessment(req)

            exp_e3 = expected_engine3_results[wc]
            self.assertEqual(e3_res.findingCategory, exp_e3["category"], f"Category mismatch for {wc}")
            self.assertEqual(e3_res.score, exp_e3["score"], f"Score mismatch for {wc}")
            self.assertEqual(e3_res.confidence, exp_e3["conf"], f"Confidence mismatch for {wc}")

            exp_comp = expected_composite_scores[wc]
            self.assertEqual(assessment.assessmentSummary.verificationPriorityScore, exp_comp, f"Composite score mismatch for {wc}")

    # -----------------------------------------------------------------------
    # 25. Non-Regression: Engine 1 and Engine 2 Logic & Calibration Untouched
    # -----------------------------------------------------------------------
    def test_25_engine_1_and_engine_2_non_regression(self):
        """Verify Engine 1 (Cost Anomaly) and Engine 2 (Delay Prediction) run identically and remain untouched."""
        with open(FIXTURES_PATH, "r", encoding="utf-8") as f:
            fixtures = json.load(f)

        req1 = _build_request_from_fixture(fixtures[0])

        # Engine 1 (Cost Anomaly): Unit rate ₹5,800 vs peer mean ₹3,600 (std=423.41) -> Z=+2.8341 -> score=62.00, conf=0.94
        cost_res = evaluate_cost_anomaly(req1.costAnalysisItems, req1.projectMaster, req1.financials)
        self.assertEqual(cost_res.status, "EVALUATED")
        self.assertEqual(cost_res.score, 62.00)
        self.assertEqual(cost_res.confidence, 0.94)
        self.assertEqual(cost_res.findingCategory, "ELEVATED_UNIT_RATE")

        # Engine 2 (Delay Prediction): Elapsed 170 days / 182 allocated (93.4%) vs 80% progress -> MODERATE_SCHEDULE_RISK (score=38.97, conf=0.88)
        delay_res = evaluate_delay_risk(req1.timeline, req1.reportedContractorRecord, req1.financials)
        self.assertEqual(delay_res.status, "EVALUATED")
        self.assertEqual(delay_res.score, 38.97)
        self.assertEqual(delay_res.confidence, 0.88)
        self.assertEqual(delay_res.findingCategory, "MODERATE_SCHEDULE_RISK")


if __name__ == "__main__":
    unittest.main()
