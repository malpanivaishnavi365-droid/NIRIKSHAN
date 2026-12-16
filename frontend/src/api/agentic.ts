import axios from 'axios';
import { apiClient } from './client';

export interface CitizenIntakeDraft {
  workflowType: 'JAN_AAVASHYAKTA' | 'GROUND_OBSERVATION' | 'EXISTING_PROJECT_COMPLAINT';
  detectedLanguage: 'mr' | 'hi' | 'en';
  title: string;
  category: string;
  subcategory: string;
  description: string;
  locationText?: string | null;
  district?: string | null;
  relatedProjectCode?: string | null;
  urgency: 'LOW' | 'MEDIUM' | 'HIGH';
  estimatedPeopleAffected?: number | null;
  missingInformation: string[];
  supportingEvidenceHints: string[];
  requiresConfirmation: boolean;
  responseMessage: string;
}

export interface CitizenIntakeResult {
  traceId: string;
  draft: CitizenIntakeDraft;
  classification: {
    category: string;
    subcategory: string;
    responsibleDepartmentCandidate: string;
    confidence: number;
    explanation: string;
  };
  similarCases: {
    referenceId: string;
    title: string;
    category: string;
    district?: string | null;
    similarityScore: number;
    resolutionSummary?: string | null;
  }[];
  duplicateAnalysis: {
    hasPotentialDuplicates: boolean;
    rootIncidentReference?: string | null;
    relatedReferences: string[];
    similarityExplanation: string;
    retainsIndividualRecords: boolean;
  };
  policyEvaluation: {
    sensitiveCase: boolean;
    confidenceBand: string;
    outcome: string;
    humanReviewRequired: boolean;
    policyReason: string;
  };
  grievancePriorityScore: number;
  grievancePriorityFactors: string[];
  source: 'AI_SERVICE' | 'LOCAL_STRUCTURED_PREVIEW';
}

export interface SanitizedTraceItem {
  traceId: string;
  agentName: string;
  actorType: string;
  confidence: number;
  durationMs: number;
  decisionSummary?: string | null;
  policyReason?: string | null;
  executionResult: string;
  executedAt: string;
}

export interface CitizenDisputeItem {
  id: string;
  disputeReferenceId: string;
  targetType: string;
  targetReferenceId: string;
  disputeReason: string;
  status: string;
  routedToDistrict?: string | null;
  createdAt: string;
}

const AI_BASE_URL = import.meta.env.VITE_AI_SERVICE_URL || 'http://localhost:8000/api/v1';

export const runCitizenAiIntake = async (
  text: string,
  preferredLanguage?: 'mr' | 'hi' | 'en',
  district?: string,
  existingRecords: Record<string, unknown>[] = []
): Promise<CitizenIntakeResult> => {
  try {
    const res = await axios.post(
      `${AI_BASE_URL}/ai/agents/citizen-intake`,
      { text, preferredLanguage, district, existingRecords },
      { timeout: 6000 }
    );
    return { ...res.data, source: 'AI_SERVICE' };
  } catch {
    // Deterministic local multilingual draft structuring when AI microservice is offline
    const lower = text.toLowerCase();
    const hasDevanagari = /[\u0900-\u097F]/.test(text);
    const lang: 'mr' | 'hi' | 'en' =
      preferredLanguage ||
      (hasDevanagari
        ? /आहे|पाणी|रस्ता|शाळा|गावात|गरज|नाही/.test(text)
          ? 'mr'
          : 'hi'
        : 'en');

    const category = /water|handpump|पाणी|पानी|हैंडपंप/.test(lower)
      ? 'DRINKING_WATER'
      : /road|bridge|रस्ता|सड़क/.test(lower)
      ? 'ROADS'
      : /school|शाळा|स्कूल/.test(lower)
      ? 'EDUCATION'
      : /health|hospital|दवाखाना|अस्पताल/.test(lower)
      ? 'HEALTH'
      : 'OTHER';

    const isObs = /missing|board|locked|incomplete|बंद|अपूर्ण|अधूरा|बोर्ड/.test(lower);
    const codeMatch = text.match(/MPLADS-\d{4}-[A-Z]{2,5}-\d{3,}/i);
    const workflowType = codeMatch
      ? 'EXISTING_PROJECT_COMPLAINT'
      : isObs
      ? 'GROUND_OBSERVATION'
      : 'JAN_AAVASHYAKTA';

    const sensitive = /bribe|corruption|fraud|threat|रिश्वत|भ्रष्टाचार|लाच/.test(lower);
    const missing: string[] = [];
    if (!district) missing.push('District');
    if (text.trim().length < 25) missing.push('Specific village/locality details');

    return {
      traceId: `local-${Date.now()}`,
      source: 'LOCAL_STRUCTURED_PREVIEW',
      draft: {
        workflowType,
        detectedLanguage: lang,
        title: text.trim().split('\n')[0].slice(0, 100),
        category,
        subcategory: category.replace(/_/g, ' '),
        description: text.trim(),
        district: district || null,
        relatedProjectCode: codeMatch ? codeMatch[0].toUpperCase() : null,
        urgency: /urgent|emergency|तातडी|तुरंत/.test(lower) ? 'HIGH' : 'MEDIUM',
        missingInformation: missing,
        supportingEvidenceHints: ['Site photograph (optional)'],
        requiresConfirmation: true,
        responseMessage:
          lang === 'mr'
            ? 'संरचित मसुदा तयार आहे. कृपया तपासून पुष्टी करा.'
            : lang === 'hi'
            ? 'संरचित मसौदा तैयार है। कृपया जांचकर पुष्टि करें।'
            : 'Structured draft ready. Please review and confirm before submitting.',
      },
      classification: {
        category,
        subcategory: category.replace(/_/g, ' '),
        responsibleDepartmentCandidate: 'District Authority / Implementing Agency',
        confidence: 0.72,
        explanation: 'Structured locally while AI service is offline.',
      },
      similarCases: [],
      duplicateAnalysis: {
        hasPotentialDuplicates: false,
        relatedReferences: [],
        similarityExplanation: 'Connect AI service + backend for live historical duplicate lookup.',
        retainsIndividualRecords: true,
      },
      policyEvaluation: {
        sensitiveCase: sensitive,
        confidenceBand: 'MEDIUM',
        outcome: sensitive ? 'MANDATORY_HUMAN_REVIEW' : 'REVIEWER_CONFIRMATION',
        humanReviewRequired: true,
        policyReason: sensitive
          ? 'Sensitive policy trigger: mandatory human officer review required.'
          : 'Requires citizen confirmation and authorized reviewer review.',
      },
      grievancePriorityScore: sensitive ? 50 : 35,
      grievancePriorityFactors: ['Base intake weight: 20.0', 'Urgency & policy evaluation applied'],
    };
  }
};

export const submitCitizenDispute = async (
  targetType: 'REQUEST' | 'OBSERVATION',
  targetReferenceId: string,
  disputeReason: string
): Promise<CitizenDisputeItem> => {
  const res = await apiClient.post<CitizenDisputeItem>('/public/agentic/disputes', {
    targetType,
    targetReferenceId,
    disputeReason,
  });
  return res.data;
};

export const fetchSanitizedObservability = async (): Promise<SanitizedTraceItem[]> => {
  try {
    const res = await apiClient.get<{ traces: SanitizedTraceItem[] }>('/public/agentic/observability');
    return res.data.traces || [];
  } catch {
    const res = await axios.get<{ traces: SanitizedTraceItem[] }>(`${AI_BASE_URL}/ai/observability/traces`, {
      timeout: 4000,
    });
    return res.data.traces || [];
  }
};

export const fetchReviewerDisputes = async (): Promise<CitizenDisputeItem[]> => {
  const res = await apiClient.get<CitizenDisputeItem[]>('/reviewer/agentic/disputes');
  return res.data;
};

export interface DepartmentLeaderboardEntry {
  departmentName: string;
  category: string;
  totalRequests: number;
  resolvedOrForwarded: number;
  pendingReview: number;
  resolutionRatePct: number;
  onTimeSlaPct: number;
}

export const fetchDepartmentLeaderboard = async (): Promise<DepartmentLeaderboardEntry[]> => {
  const res = await apiClient.get<DepartmentLeaderboardEntry[]>('/reviewer/agentic/department-leaderboard');
  return res.data;
};

export const evaluateReviewerSla = async (payload: {
  targetEntityType: string;
  targetEntityId: string;
  referenceId: string;
  district?: string;
  state?: string;
  ageHours: number;
  slaDeadlineHours: number;
  departmentPendingCount: number;
  historicalSampleCount: number;
}) => {
  const res = await apiClient.post('/reviewer/agentic/sla', payload);
  return res.data;
};
