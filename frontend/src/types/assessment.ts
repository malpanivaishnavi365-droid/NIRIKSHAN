// TypeScript definitions for NIRIKSHAN Assessment & Risk Types

export type PriorityLevel = 'NOT_EVALUATED' | 'LOW' | 'MODERATE' | 'HIGH' | 'CRITICAL';

export type CompletenessStatus = 
  | 'COMPLETE_EVALUATION' 
  | 'INSUFFICIENT_EVIDENCE_FIELD_VERIFICATION_RECOMMENDED';

export type EngineStatus = 'EVALUATED' | 'UNAVAILABLE' | 'INSUFFICIENT_DATA' | 'FAILED';

export interface AssessmentSummary {
  projectId: string;
  verificationPriorityScore: number | null; // Null if no engines evaluated
  priorityLevel: PriorityLevel;
  dataCompletenessIndex: number; // 0.0 to 1.0
  completenessStatus: CompletenessStatus;
  evaluatedAt: string;
  modelVersion: string;
  disclaimer: string;
}

export interface EngineResult {
  status: EngineStatus;
  score: number | null;
  confidence: number | null;
  confidenceNote?: string;
  limitations?: string;
  supportingEvidenceRefs: string[];
  supportingProjectRefs: string[];
  supportingRecordRefs: string[];
}

export interface VisualEvidenceResult extends EngineResult {
  trackAMetadataConsistencyScore?: number | null;
  trackBStageClassificationScore?: number | null;
}

export interface EngineResultsCollection {
  costAnomaly: EngineResult;
  duplicateRisk: EngineResult;
  delayRisk: EngineResult;
  progressSpendDivergence: EngineResult;
  visualEvidence: VisualEvidenceResult;
}

export interface PrimaryRiskDriver {
  factor: string;
  impact: string;
  description: string;
  supportingEvidenceRefs: string[];
  supportingProjectRefs: string[];
  supportingRecordRefs: string[];
}

export interface SuggestedFieldCheckpoint {
  checkpoint: string;
  targetEvidenceRef?: string;
}

export interface AssessmentResponse {
  assessmentSummary: AssessmentSummary;
  engineResults: EngineResultsCollection;
  crossEvidenceTriangulation: {
    isMbExpenditureSynchronized: boolean | null;
    isVisualStageConsistent: boolean | null;
    isGeotagWithinTolerance: boolean | null;
    duplicateSpatialFound: boolean | null;
  };
  explainability: {
    primaryRiskDrivers: PrimaryRiskDriver[];
    suggestedFieldCheckpoints: SuggestedFieldCheckpoint[];
  };
}
