import sys
import unittest
from unittest.mock import MagicMock

try:
    import pydantic  # noqa: F401
except ImportError:
    class MockBaseModel:
        def __init__(self, **kwargs):
            for cls in reversed(type(self).__mro__):
                for k, v in cls.__dict__.items():
                    if not k.startswith("_") and not callable(v):
                        setattr(self, k, v() if isinstance(v, type) and v in (list, dict) else (list(v) if isinstance(v, list) else (dict(v) if isinstance(v, dict) else v)))
            for k, v in kwargs.items():
                setattr(self, k, v)

        def model_dump(self):
            return self.__dict__

    mock_pydantic = MagicMock()
    mock_pydantic.BaseModel = MockBaseModel
    mock_pydantic.Field = lambda default=None, default_factory=None, **kwargs: (
        default_factory() if default_factory is not None else (None if default is ... else default)
    )
    sys.modules["pydantic"] = mock_pydantic

from app.agents.intake_classifier import detect_language, run_intake_and_classification
from app.agents.policy_sla_verification import (
    compute_grievance_priority,
    evaluate_policy_gate,
    run_sla_prediction,
    run_verification_assistant,
)
from app.agents.rag_duplicate import run_rag_and_duplicate_agents
from app.observability.tracer import get_sanitized_traces, record_agent_span, sanitize_text
from app.schemas.agentic import (
    InspectorAssistanceRequest,
    PolicyEvaluationRequest,
    SlaPredictionRequest,
)


class TestAgenticLayer(unittest.TestCase):

    def test_01_marathi_intake_structures_draft_and_requires_confirmation(self):
        text = "आमच्या गावात पिण्याच्या पाण्याची खूप गरज आहे, हैंडपंप बंद आहे आणि 200 लोक त्रासलेले आहेत."
        draft, clf = run_intake_and_classification(text, district="Varanasi")
        self.assertEqual(draft.detectedLanguage, "mr")
        self.assertTrue(draft.requiresConfirmation)
        self.assertEqual(draft.category, "DRINKING_WATER")
        self.assertEqual(draft.estimatedPeopleAffected, 200)
        self.assertGreater(clf.confidence, 0.5)

    def test_02_hindi_and_english_intake_distinguish_workflows(self):
        hi_obs, _ = run_intake_and_classification("स्कूल के पास सूचना बोर्ड नहीं लगा है और काम अधूरा है।", district="Varanasi")
        self.assertEqual(hi_obs.detectedLanguage, "hi")
        self.assertEqual(hi_obs.workflowType, "GROUND_OBSERVATION")

        proj_comp, _ = run_intake_and_classification("Road cracks visible on MPLADS-2024-VNS-001", district="Varanasi")
        self.assertEqual(proj_comp.workflowType, "EXISTING_PROJECT_COMPLAINT")
        self.assertEqual(proj_comp.relatedProjectCode, "MPLADS-2024-VNS-001")

    def test_03_sensitive_policy_blocks_auto_close_and_requires_human_review(self):
        policy = evaluate_policy_gate(
            PolicyEvaluationRequest(
                workflowType="EXISTING_PROJECT_COMPLAINT",
                category="ROADS",
                text="Contractor demanded a bribe and threatened villagers near the school.",
                confidence=0.95,
            )
        )
        self.assertTrue(policy.sensitiveCase)
        self.assertTrue(policy.humanReviewRequired)
        self.assertFalse(policy.autoClosePermitted)
        self.assertFalse(policy.autoRejectPermitted)
        self.assertEqual(policy.outcome, "MANDATORY_HUMAN_REVIEW")

    def test_04_low_confidence_gate_routes_to_mandatory_human_review(self):
        policy = evaluate_policy_gate(
            PolicyEvaluationRequest(
                workflowType="JAN_AAVASHYAKTA",
                category="OTHER",
                text="Need help in village",
                confidence=0.45,
            )
        )
        self.assertEqual(policy.confidenceBand, "LOW")
        self.assertTrue(policy.humanReviewRequired)
        self.assertEqual(policy.outcome, "MANDATORY_HUMAN_REVIEW")

    def test_05_rag_and_duplicate_grouping_retains_individual_records(self):
        history = [
            {
                "referenceId": "JA-2026-AAA111",
                "title": "Drinking water handpump repair in Rampur",
                "description": "Handpump dried up near Rampur primary school",
                "category": "DRINKING_WATER",
                "district": "Varanasi",
                "resolutionSummary": "Forwarded to Jal Nigam",
            }
        ]
        cases, dup = run_rag_and_duplicate_agents(
            "Drinking water handpump needed near Rampur school",
            "DRINKING_WATER",
            "Varanasi",
            None,
            history,
        )
        self.assertEqual(len(cases), 1)
        self.assertTrue(dup.hasPotentialDuplicates)
        self.assertTrue(dup.retainsIndividualRecords)
        self.assertIn("JA-2026-AAA111", dup.relatedReferences)

    def test_06_verification_assistant_highlights_claimed_vs_observed_and_missing_exif(self):
        out = run_verification_assistant(
            InspectorAssistanceRequest(
                workCode="MPLADS-2024-VNS-001",
                projectTitle="Baragaon CC Road",
                workCategory="ROADS",
                reportedProgressPct=80.0,
                observedProgressPct=35.0,
                observedStage="FOUNDATION",
                claimedStage="FINISHING",
                hasExif=False,
                photoCount=1,
            )
        )
        self.assertTrue(out.claimedVsObservedDiscrepancy)
        self.assertEqual(out.discrepancySeverity, "HIGH")
        self.assertTrue(out.reviewerEscalationRecommended)
        self.assertIn("EXIF metadata unavailable", out.metadataDistinction["extractedMetadata"])

    def test_07_sla_prediction_returns_unavailable_without_history_or_age(self):
        res = run_sla_prediction(SlaPredictionRequest(referenceId="JA-2026-1", ageHours=0.0, historicalSampleCount=0))
        self.assertEqual(res.delayRisk, "UNAVAILABLE")
        self.assertIsNone(res.confidence)

        high = run_sla_prediction(
            SlaPredictionRequest(
                referenceId="JA-2026-2", ageHours=160.0, slaDeadlineHours=168.0,
                departmentPendingCount=12, historicalSampleCount=15
            )
        )
        self.assertEqual(high.delayRisk, "HIGH")
        self.assertIsNotNone(high.recommendedEscalation)

    def test_08_observability_sanitizes_phone_and_email(self):
        cleaned = sanitize_text("Call 9876543210 or test@example.com for details")
        self.assertNotIn("9876543210", cleaned)
        self.assertNotIn("test@example.com", cleaned)
        record_agent_span("trace-test", "IntakeAgent", 1.2, "SUCCESS", output_summary=cleaned)
        traces = get_sanitized_traces(5)
        self.assertGreaterEqual(len(traces), 1)

    def test_09_grievance_priority_is_explainable_and_separate_from_vps(self):
        score, factors = compute_grievance_priority("HIGH", 500, True, 3)
        self.assertGreater(score, 60.0)
        self.assertGreaterEqual(len(factors), 4)

    def test_10_384d_vector_embeddings_and_cross_lingual_rag(self):
        from app.agents.rag_duplicate import VECTOR_INDEX, cosine_similarity_384d, embed_text_384d

        v_mr = embed_text_384d("गावात पिण्याचे पाणी नाही")
        v_en = embed_text_384d("Drinking water shortage in village")
        self.assertEqual(len(v_mr), 384)
        self.assertGreater(cosine_similarity_384d(v_mr, v_en), 0.15)

        cases, _ = run_rag_and_duplicate_agents(
            "गावात पिण्याचे पाणी आणि हैंडपंप गरज आहे",
            "DRINKING_WATER",
            "Varanasi",
            None,
            [{"referenceId": "JA-2026-VEC1", "title": "Drinking water handpump needed", "description": "Water pipeline", "category": "DRINKING_WATER", "district": "Varanasi"}],
        )
        self.assertEqual(len(cases), 1)
        self.assertEqual(cases[0].embeddingDim, 384)
        self.assertIsNotNone(cases[0].vectorScore384d)
        self.assertGreaterEqual(VECTOR_INDEX.stats()["indexedCases"], 1)


if __name__ == "__main__":
    unittest.main()
