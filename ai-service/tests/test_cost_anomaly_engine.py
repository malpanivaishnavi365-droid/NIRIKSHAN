import json
import math
import sys
import unittest
from pathlib import Path
from unittest.mock import MagicMock

# Lightweight stubs for external packages when running in uninstalled/scaffold-only environments
if "pydantic" not in sys.modules:
    class MockBaseModel:
        def __init__(self, **kwargs):
            for k, v in kwargs.items():
                setattr(self, k, v)
        def model_dump(self):
            return self.__dict__
    mock_pydantic = MagicMock()
    mock_pydantic.BaseModel = MockBaseModel
    mock_pydantic.Field = lambda default=None, default_factory=None, **kwargs: default if default is not None else (default_factory() if default_factory else None)
    sys.modules["pydantic"] = mock_pydantic

if "pydantic_settings" not in sys.modules:
    mock_settings = MagicMock()
    mock_settings.BaseSettings = sys.modules["pydantic"].BaseModel
    sys.modules["pydantic_settings"] = mock_settings

WORKSPACE_ROOT = Path(__file__).resolve().parent.parent.parent
sys.path.insert(0, str(WORKSPACE_ROOT / "ai-service"))

from app.engines.cost_anomaly import evaluate_cost_anomaly
from app.schemas.assessment import (
    CostAnalysisItemInput,
    CostAnomalyEngineResult,
    FinancialsInput,
    PeerGroupStatisticsInput,
    ProjectMasterInput,
)


class TestCostAnomalyEngine(unittest.TestCase):
    """Test suite for Engine 1: Granular Cost Anomaly Detection Engine."""

    @classmethod
    def setUpClass(cls):
        fixtures_path = WORKSPACE_ROOT / "synthetic-data" / "fixtures" / "assessment_requests.json"
        with open(fixtures_path, "r", encoding="utf-8") as f:
            cls.fixtures = json.load(f)

    def _create_sample_peer_stats(
        self,
        sample_count=142,
        mean_rate=4920.0,
        std_dev=310.5,
        median_rate=4910.0,
        p25=4770.0,
        p75=5070.0,
    ):
        return PeerGroupStatisticsInput(
            sampleCount=sample_count,
            meanRate=mean_rate,
            stdDevRate=std_dev,
            medianRate=median_rate,
            p25Rate=p25,
            p75Rate=p75,
            ratePeriod="2024-2025",
            selectionCriteria="Exact item_code + M20_CONCRETE + cum + Varanasi_Plain + SoR-2022",
            confidenceLimitation="Robust synthetic peer group",
        )

    def test_1_normal_comparable_project_costs(self):
        """Verify normal comparable unit costs produce LOW score and NORMAL_COST_ALIGNMENT."""
        peer_stats = self._create_sample_peer_stats(
            sample_count=86,
            mean_rate=44200.0,
            std_dev=1800.0,
        )
        item = CostAnalysisItemInput(
            evidenceRef="ev-mb-entry-normal",
            sorItemCode="ELEC-SOLAR-HM-02",
            normalizedDescription="Solar lighting unit",
            quantity=12.0,
            unitOfMeasure="nos",
            claimedRate=45000.0,  # Z = (45000 - 44200) / 1800 = +0.44
            region="Varanasi_Plain",
            peerGroupStatistics=peer_stats,
        )

        result = evaluate_cost_anomaly([item])

        self.assertIsInstance(result, CostAnomalyEngineResult)
        self.assertEqual(result.status, "EVALUATED")
        self.assertEqual(result.findingCategory, "NORMAL_COST_ALIGNMENT")
        self.assertIsNotNone(result.score)
        self.assertLess(result.score, 25.0)  # Low verification priority
        self.assertEqual(result.confidence, 0.88)
        self.assertIn("within normal expected distribution", result.explanation)
        self.assertEqual(len(result.supportingEvidenceRefs), 1)
        self.assertEqual(result.supportingEvidenceRefs[0], "ev-mb-entry-normal")

    def test_2_unusually_high_comparable_unit_costs(self):
        """Verify unusually high unit costs produce elevated score and ELEVATED_UNIT_RATE."""
        peer_stats = self._create_sample_peer_stats(
            sample_count=142,
            mean_rate=4920.0,
            std_dev=310.5,
        )
        item = CostAnalysisItemInput(
            evidenceRef="ev-mb-entry-1",
            sorItemCode="PWD-ROAD-CC-04",
            normalizedDescription="Cement Concrete 1:2:4 M20 grade",
            specificationGrade="M20_CONCRETE",
            quantity=320.5,
            unitOfMeasure="cum",
            claimedRate=5800.0,  # Z = +2.8341
            region="Varanasi_Plain",
            peerGroupStatistics=peer_stats,
        )

        result = evaluate_cost_anomaly([item])

        self.assertEqual(result.status, "EVALUATED")
        self.assertEqual(result.findingCategory, "ELEVATED_UNIT_RATE")
        self.assertEqual(result.score, 62.0)  # Matches ARCHITECTURE_NOTES.md line 814
        self.assertEqual(result.confidence, 0.94)
        self.assertIn("+2.83 standard deviations", result.explanation)
        self.assertIn("ev-mb-entry-1", result.supportingEvidenceRefs)

        # Confirm non-accusatory language
        lower_explanation = result.explanation.lower()
        lower_rec = result.humanVerificationRecommendation.lower()
        for forbidden in ["fraud", "corruption", "guilt", "crime", "illegal", "embezzlement"]:
            self.assertNotIn(forbidden, lower_explanation)
            self.assertNotIn(forbidden, lower_rec)

    def test_3_unusually_low_comparable_unit_costs(self):
        """Verify unusually low unit costs produce SUB_BASELINE_UNIT_RATE with quality verification."""
        peer_stats = self._create_sample_peer_stats(
            sample_count=142,
            mean_rate=4920.0,
            std_dev=310.5,
        )
        item = CostAnalysisItemInput(
            evidenceRef="ev-mb-entry-low",
            sorItemCode="PWD-ROAD-CC-04",
            normalizedDescription="Cement Concrete 1:2:4 M20 grade",
            quantity=300.0,
            unitOfMeasure="cum",
            claimedRate=3900.0,  # Z = (3900 - 4920) / 310.5 = -3.28
            region="Varanasi_Plain",
            peerGroupStatistics=peer_stats,
        )

        result = evaluate_cost_anomaly([item])

        self.assertEqual(result.status, "EVALUATED")
        self.assertEqual(result.findingCategory, "SUB_BASELINE_UNIT_RATE")
        self.assertIsNotNone(result.score)
        self.assertTrue(20.0 <= result.score <= 50.0)
        self.assertIn("material quality test reports", result.humanVerificationRecommendation)

    def test_4_missing_financial_information_evaluates_unit_rates(self):
        """Verify engine safely evaluates unit rates even when financial allocation is None."""
        peer_stats = self._create_sample_peer_stats(sample_count=50, mean_rate=5000.0, std_dev=200.0)
        item = CostAnalysisItemInput(
            evidenceRef="ev-mb-nofin",
            sorItemCode="ITEM-01",
            normalizedDescription="Item without financials",
            quantity=10.0,
            unitOfMeasure="cum",
            claimedRate=5100.0,
            region="District_A",
            peerGroupStatistics=peer_stats,
        )

        result = evaluate_cost_anomaly(items=[item], financials=None)

        self.assertEqual(result.status, "EVALUATED")
        self.assertIsNotNone(result.score)

    def test_5_missing_mb_information_returns_insufficient_data(self):
        """Verify empty or None items list returns INSUFFICIENT_DATA with null score."""
        result_empty = evaluate_cost_anomaly([])
        self.assertEqual(result_empty.status, "INSUFFICIENT_DATA")
        self.assertIsNone(result_empty.score)
        self.assertIsNone(result_empty.confidence)
        self.assertEqual(result_empty.findingCategory, "INSUFFICIENT_DATA")

        result_none = evaluate_cost_anomaly(None)
        self.assertEqual(result_none.status, "INSUFFICIENT_DATA")
        self.assertIsNone(result_none.score)

    def test_6_incomparable_or_missing_peer_statistics(self):
        """Verify items lacking peer statistics return INSUFFICIENT_DATA without false anomaly."""
        item = CostAnalysisItemInput(
            evidenceRef="ev-mb-nopeer",
            sorItemCode="SPECIAL-CUSTOM-01",
            normalizedDescription="Custom proprietary structure",
            quantity=1.0,
            unitOfMeasure="nos",
            claimedRate=100000.0,
            region="Unknown",
            peerGroupStatistics=None,  # No peer data
        )

        result = evaluate_cost_anomaly([item])

        self.assertEqual(result.status, "INSUFFICIENT_DATA")
        self.assertIsNone(result.score)
        self.assertEqual(result.findingCategory, "INSUFFICIENT_DATA")
        self.assertIn("ev-mb-nopeer", result.supportingEvidenceRefs)

    def test_7_insufficient_sample_size_below_threshold(self):
        """Verify peer groups with sample count < 10 return INSUFFICIENT_DATA."""
        small_stats = self._create_sample_peer_stats(sample_count=4)  # Below threshold of 10
        item = CostAnalysisItemInput(
            evidenceRef="ev-mb-smallsample",
            sorItemCode="RARE-ITEM-01",
            normalizedDescription="Rare item with few peers",
            quantity=5.0,
            unitOfMeasure="nos",
            claimedRate=10000.0,
            region="Varanasi_Plain",
            peerGroupStatistics=small_stats,
        )

        result = evaluate_cost_anomaly([item])

        self.assertEqual(result.status, "INSUFFICIENT_DATA")
        self.assertIsNone(result.score)
        self.assertIn("minimum 10 required", result.explanation)

    def test_8_invalid_or_inconsistent_numerical_inputs(self):
        """Verify non-positive or corrupted numbers are flagged gracefully."""
        item_neg_rate = CostAnalysisItemInput(
            evidenceRef="ev-mb-negrate",
            sorItemCode="ITEM-NEG",
            normalizedDescription="Item with negative rate",
            quantity=10.0,
            unitOfMeasure="cum",
            claimedRate=-500.0,
            region="Varanasi_Plain",
            peerGroupStatistics=None,
        )

        result = evaluate_cost_anomaly([item_neg_rate])

        self.assertEqual(result.status, "INSUFFICIENT_DATA")
        self.assertEqual(result.findings[0].category, "INVALID_NUMERICAL_INPUT")
        self.assertIn("ev-mb-negrate", result.supportingEvidenceRefs)

    def test_9_cost_exceeds_sanction_allocation(self):
        """Verify single item cost exceeding total project sanction triggers COST_EXCEEDS_SANCTION."""
        peer_stats = self._create_sample_peer_stats(mean_rate=5000.0, std_dev=200.0)
        item = CostAnalysisItemInput(
            evidenceRef="ev-mb-oversanction",
            sorItemCode="ITEM-BIG",
            normalizedDescription="Over-sanction item",
            quantity=500.0,
            unitOfMeasure="cum",
            claimedRate=5000.0,  # Total: 2,500,000
            region="Varanasi_Plain",
            peerGroupStatistics=peer_stats,
        )
        financials = FinancialsInput(sanctionedAmount=1500000.0)  # Sanction: 1,500,000

        result = evaluate_cost_anomaly([item], financials=financials)

        self.assertEqual(result.status, "EVALUATED")
        self.assertEqual(result.findingCategory, "COST_EXCEEDS_SANCTION")
        self.assertGreaterEqual(result.score, 90.0)
        self.assertIn("exceeds the total sanctioned amount", result.explanation)

    def test_10_deterministic_results_for_identical_inputs(self):
        """Verify identical inputs produce bit-for-bit deterministic results."""
        peer_stats = self._create_sample_peer_stats()
        item = CostAnalysisItemInput(
            evidenceRef="ev-mb-det",
            sorItemCode="PWD-ROAD-CC-04",
            normalizedDescription="Cement Concrete",
            quantity=320.5,
            unitOfMeasure="cum",
            claimedRate=5800.0,
            region="Varanasi_Plain",
            peerGroupStatistics=peer_stats,
        )

        res_1 = evaluate_cost_anomaly([item])
        res_2 = evaluate_cost_anomaly([item])

        self.assertEqual(res_1.score, res_2.score)
        self.assertEqual(res_1.confidence, res_2.confidence)
        self.assertEqual(res_1.findingCategory, res_2.findingCategory)
        self.assertEqual(res_1.explanation, res_2.explanation)
        self.assertEqual(res_1.limitations, res_2.limitations)
        self.assertEqual(res_1.humanVerificationRecommendation, res_2.humanVerificationRecommendation)

    def test_11_evidence_references_in_every_generated_finding(self):
        """Verify every generated CostFinding retains exact source evidenceRef."""
        peer_stats = self._create_sample_peer_stats()
        items = [
            CostAnalysisItemInput(
                evidenceRef=f"ev-mb-folio-{i}",
                sorItemCode=f"CODE-{i}",
                normalizedDescription=f"Description {i}",
                quantity=10.0 * i,
                unitOfMeasure="cum",
                claimedRate=5000.0,
                region="Varanasi_Plain",
                peerGroupStatistics=peer_stats,
            )
            for i in range(1, 4)
        ]

        result = evaluate_cost_anomaly(items)

        self.assertEqual(len(result.findings), 3)
        for i, finding in enumerate(result.findings, start=1):
            self.assertEqual(finding.evidenceRef, f"ev-mb-folio-{i}")
            self.assertIn(f"ev-mb-folio-{i}", result.supportingEvidenceRefs)

    def test_12_evaluation_of_all_five_synthetic_fixtures(self):
        """Verify evaluate_cost_anomaly runs accurately across all 5 synthetic fixture requests."""
        expected_categories = [
            "ELEVATED_UNIT_RATE",     # Project 1: Z = +2.83 (5800 vs 4920)
            "NORMAL_COST_ALIGNMENT",  # Project 2: Z = +0.44 (45000 vs 44200)
            "NORMAL_COST_ALIGNMENT",  # Project 3: Z = +0.24 (4900 vs 4850)
            "NORMAL_COST_ALIGNMENT",  # Project 4: Z = +0.28 (3200 vs 3150)
            "NORMAL_COST_ALIGNMENT",  # Project 5: Z = +0.54 (6800 vs 6650)
        ]

        expected_scores = [62.0, 14.4, 12.4, 12.8, 15.4]

        for idx, req_data in enumerate(self.fixtures):
            cost_items_data = req_data.get("costAnalysisItems", [])
            items = []
            for cdata in cost_items_data:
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

            fin_data = req_data.get("financials")
            fin = FinancialsInput(**fin_data) if fin_data else None

            result = evaluate_cost_anomaly(items=items, financials=fin)

            self.assertEqual(result.status, "EVALUATED")
            self.assertEqual(result.findingCategory, expected_categories[idx])
            self.assertEqual(result.score, expected_scores[idx])
            self.assertTrue(len(result.supportingEvidenceRefs) > 0)

    def test_13_zero_or_negative_peer_standard_deviation(self):
        """Verify zero or negative peer standard deviation is flagged as INVALID_PEER_STATISTICS."""
        # Zero standard deviation
        stats_zero = self._create_sample_peer_stats(std_dev=0.0)
        item_zero = CostAnalysisItemInput(
            evidenceRef="ev-mb-zerostd",
            sorItemCode="ITEM-ZERO",
            normalizedDescription="Item with zero std dev",
            quantity=10.0,
            unitOfMeasure="cum",
            claimedRate=5000.0,
            region="Varanasi_Plain",
            peerGroupStatistics=stats_zero,
        )
        res_zero = evaluate_cost_anomaly([item_zero])
        self.assertEqual(res_zero.status, "INSUFFICIENT_DATA")
        self.assertIsNone(res_zero.score)
        self.assertEqual(res_zero.findings[0].category, "INVALID_PEER_STATISTICS")

        # Negative standard deviation
        stats_neg = self._create_sample_peer_stats(std_dev=-25.0)
        item_neg = CostAnalysisItemInput(
            evidenceRef="ev-mb-negstd",
            sorItemCode="ITEM-NEGSTD",
            normalizedDescription="Item with negative std dev",
            quantity=10.0,
            unitOfMeasure="cum",
            claimedRate=5000.0,
            region="Varanasi_Plain",
            peerGroupStatistics=stats_neg,
        )
        res_neg = evaluate_cost_anomaly([item_neg])
        self.assertEqual(res_neg.status, "INSUFFICIENT_DATA")
        self.assertIsNone(res_neg.score)
        self.assertEqual(res_neg.findings[0].category, "INVALID_PEER_STATISTICS")

    def test_14_nan_and_infinite_claimed_rates(self):
        """Verify NaN, +Inf, -Inf claimed rates are rejected as INVALID_NUMERICAL_INPUT."""
        peer_stats = self._create_sample_peer_stats()

        for bad_rate in [float("nan"), float("inf"), float("-inf")]:
            item = CostAnalysisItemInput(
                evidenceRef="ev-mb-badrate",
                sorItemCode="ITEM-BADRATE",
                normalizedDescription="Item with non-finite rate",
                quantity=10.0,
                unitOfMeasure="cum",
                claimedRate=bad_rate,
                region="Varanasi_Plain",
                peerGroupStatistics=peer_stats,
            )
            res = evaluate_cost_anomaly([item])
            self.assertEqual(res.status, "INSUFFICIENT_DATA")
            self.assertIsNone(res.score)
            self.assertEqual(res.findings[0].category, "INVALID_NUMERICAL_INPUT")
            self.assertIn("non-finite", res.findings[0].explanation)

    def test_15_nan_and_infinite_quantity(self):
        """Verify NaN and Inf quantities are rejected as INVALID_NUMERICAL_INPUT."""
        peer_stats = self._create_sample_peer_stats()

        for bad_qty in [float("nan"), float("inf"), float("-inf")]:
            item = CostAnalysisItemInput(
                evidenceRef="ev-mb-badqty",
                sorItemCode="ITEM-BADQTY",
                normalizedDescription="Item with non-finite quantity",
                quantity=bad_qty,
                unitOfMeasure="cum",
                claimedRate=5000.0,
                region="Varanasi_Plain",
                peerGroupStatistics=peer_stats,
            )
            res = evaluate_cost_anomaly([item])
            self.assertEqual(res.status, "INSUFFICIENT_DATA")
            self.assertIsNone(res.score)
            self.assertEqual(res.findings[0].category, "INVALID_NUMERICAL_INPUT")
            self.assertIn("non-finite", res.findings[0].explanation)

    def test_16_non_finite_peer_statistics(self):
        """Verify NaN or Inf peer statistics are flagged as INVALID_PEER_STATISTICS."""
        # Non-finite mean
        stats_inf_mean = self._create_sample_peer_stats(mean_rate=float("inf"))
        item_inf_mean = CostAnalysisItemInput(
            evidenceRef="ev-mb-infmean",
            sorItemCode="ITEM-INFMEAN",
            normalizedDescription="Item with infinite peer mean",
            quantity=10.0,
            unitOfMeasure="cum",
            claimedRate=5000.0,
            region="Varanasi_Plain",
            peerGroupStatistics=stats_inf_mean,
        )
        res_mean = evaluate_cost_anomaly([item_inf_mean])
        self.assertEqual(res_mean.status, "INSUFFICIENT_DATA")
        self.assertIsNone(res_mean.score)
        self.assertEqual(res_mean.findings[0].category, "INVALID_PEER_STATISTICS")

        # NaN standard deviation
        stats_nan_std = self._create_sample_peer_stats(std_dev=float("nan"))
        item_nan_std = CostAnalysisItemInput(
            evidenceRef="ev-mb-nanstd",
            sorItemCode="ITEM-NANSTD",
            normalizedDescription="Item with NaN peer std dev",
            quantity=10.0,
            unitOfMeasure="cum",
            claimedRate=5000.0,
            region="Varanasi_Plain",
            peerGroupStatistics=stats_nan_std,
        )
        res_std = evaluate_cost_anomaly([item_nan_std])
        self.assertEqual(res_std.status, "INSUFFICIENT_DATA")
        self.assertIsNone(res_std.score)
        self.assertEqual(res_std.findings[0].category, "INVALID_PEER_STATISTICS")


if __name__ == "__main__":
    unittest.main()
