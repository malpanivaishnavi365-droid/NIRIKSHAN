import sys
import unittest
from unittest.mock import MagicMock

# Lightweight stubs for external packages when running unit tests in uninstalled/scaffold-only environments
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

from app.engines.orchestrator import compute_verification_priority_score, run_assessment
from app.schemas.assessment import (
    AssessmentContext,
    Coordinates,
    CostAnalysisItemInput,
    EngineResult,
    EngineResultsCollection,
    FinancialsInput,
    ProjectAssessmentRequest,
    ProjectMasterInput,
    VisualEvidenceEngineResult,
)


class TestScoringOrchestrator(unittest.TestCase):

    def _create_engine_collection(
        self,
        cost_status="UNAVAILABLE",
        cost_score=None,
        dup_status="UNAVAILABLE",
        dup_score=None,
        delay_status="UNAVAILABLE",
        delay_score=None,
        prog_status="UNAVAILABLE",
        prog_score=None,
        vis_status="UNAVAILABLE",
        vis_score=None,
    ) -> EngineResultsCollection:
        return EngineResultsCollection(
            costAnomaly=EngineResult(status=cost_status, score=cost_score),
            duplicateRisk=EngineResult(status=dup_status, score=dup_score),
            delayRisk=EngineResult(status=delay_status, score=delay_score),
            progressSpendDivergence=EngineResult(status=prog_status, score=prog_score),
            visualEvidence=VisualEvidenceEngineResult(status=vis_status, score=vis_score),
        )

    def test_case_1_all_five_engines_unavailable(self):
        """Case 1: All five engines UNAVAILABLE -> NOT_ASSESSED with null completeness."""
        collection = self._create_engine_collection(
            cost_status="UNAVAILABLE",
            dup_status="UNAVAILABLE",
            delay_status="UNAVAILABLE",
            prog_status="UNAVAILABLE",
            vis_status="UNAVAILABLE",
        )
        score, level, completeness_index, completeness_status = compute_verification_priority_score(collection)

        self.assertIsNone(score)
        self.assertEqual(level, "NOT_EVALUATED")
        self.assertIsNone(completeness_index)
        self.assertEqual(completeness_status, "NOT_ASSESSED")

    def test_case_2_only_cost_engine_evaluated(self):
        """Case 2: Only cost engine EVALUATED (others UNAVAILABLE) -> completeness 1.0."""
        collection = self._create_engine_collection(
            cost_status="EVALUATED",
            cost_score=40.0,
            dup_status="UNAVAILABLE",
            delay_status="UNAVAILABLE",
            prog_status="UNAVAILABLE",
            vis_status="UNAVAILABLE",
        )
        score, level, completeness_index, completeness_status = compute_verification_priority_score(collection)

        self.assertEqual(score, 40.0)
        self.assertEqual(level, "MODERATE")
        self.assertEqual(completeness_index, 1.0)
        self.assertEqual(completeness_status, "COMPLETE_EVALUATION")

    def test_case_3_cost_engine_insufficient_data_others_unavailable(self):
        """Case 3: Cost engine INSUFFICIENT_DATA and all others UNAVAILABLE -> completeness 0.0."""
        collection = self._create_engine_collection(
            cost_status="INSUFFICIENT_DATA",
            cost_score=None,
            dup_status="UNAVAILABLE",
            delay_status="UNAVAILABLE",
            prog_status="UNAVAILABLE",
            vis_status="UNAVAILABLE",
        )
        score, level, completeness_index, completeness_status = compute_verification_priority_score(collection)

        self.assertIsNone(score)
        self.assertEqual(level, "NOT_EVALUATED")
        self.assertEqual(completeness_index, 0.0)
        self.assertEqual(completeness_status, "INSUFFICIENT_EVIDENCE_FIELD_VERIFICATION_RECOMMENDED")

    def test_case_4_cost_evaluated_and_duplicate_insufficient_data(self):
        """Case 4: Cost engine EVALUATED (w=0.20) and duplicate engine INSUFFICIENT_DATA (w=0.25)
        
        Completeness = 0.20 / (0.20 + 0.25) = 0.20 / 0.45 ≈ 0.4444.
        """
        collection = self._create_engine_collection(
            cost_status="EVALUATED",
            cost_score=50.0,
            dup_status="INSUFFICIENT_DATA",
            dup_score=None,
            delay_status="UNAVAILABLE",
            prog_status="UNAVAILABLE",
            vis_status="UNAVAILABLE",
        )
        score, level, completeness_index, completeness_status = compute_verification_priority_score(collection)

        self.assertEqual(score, 50.0)
        self.assertEqual(level, "MODERATE")
        expected_completeness = round(0.20 / 0.45, 4)
        self.assertEqual(completeness_index, expected_completeness)
        self.assertEqual(completeness_status, "INSUFFICIENT_EVIDENCE_FIELD_VERIFICATION_RECOMMENDED")

    def test_case_5_one_engine_failed_others_unavailable(self):
        """Case 5: One engine FAILED and all others UNAVAILABLE -> NOT_ASSESSED,
        with failure diagnostics preserved and FAILED excluded from denominator.
        """
        collection = self._create_engine_collection(
            cost_status="FAILED",
            cost_score=None,
            dup_status="UNAVAILABLE",
            delay_status="UNAVAILABLE",
            prog_status="UNAVAILABLE",
            vis_status="UNAVAILABLE",
        )
        score, level, completeness_index, completeness_status = compute_verification_priority_score(collection)

        # FAILED engine is excluded from A, so A is empty -> NOT_ASSESSED
        self.assertIsNone(score)
        self.assertEqual(level, "NOT_EVALUATED")
        self.assertIsNone(completeness_index)
        self.assertEqual(completeness_status, "NOT_ASSESSED")

        # Failure state is preserved on the engine
        self.assertEqual(collection.costAnomaly.status, "FAILED")

    def test_case_5b_run_assessment_preserves_failed_diagnostics(self):
        """Verify run_assessment attaches execution failure diagnostics to assessment summary."""
        from unittest.mock import patch

        request = ProjectAssessmentRequest(
            assessmentContext=AssessmentContext(
                projectId="8b9e67d2-45e1-4cfa-81a2-3f5f3e2b109a",
                workCode="MPLADS-TEST-001",
                modelVersion="1.0.0-test",
            ),
            projectMaster=ProjectMasterInput(
                title="Sample Test Road",
                workCategory="ROADS",
                district="Varanasi",
                state="Uttar Pradesh",
                coordinates=Coordinates(latitude=25.3, longitude=82.9),
            ),
            financials=FinancialsInput(sanctionedAmount=0.0),  # Ensures progress engine is INSUFFICIENT_DATA
        )

        with patch("app.engines.orchestrator.evaluate_cost_anomaly", return_value=EngineResult(status="FAILED")):
            response = run_assessment(request)
            self.assertEqual(response.engineResults.costAnomaly.status, "FAILED")
            self.assertIn("DIAGNOSTIC: Execution failure in engine(s): costAnomaly", response.assessmentSummary.disclaimer)


if __name__ == "__main__":
    unittest.main()
