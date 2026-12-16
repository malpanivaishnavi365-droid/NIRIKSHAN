from typing import List, Optional, Dict, Any
from pydantic import BaseModel, Field


class CitizenIntakeRequest(BaseModel):
    text: str = Field(..., min_length=3, max_length=4000)
    preferredLanguage: Optional[str] = None
    state: Optional[str] = "Uttar Pradesh"
    district: Optional[str] = None
    relatedProjectCode: Optional[str] = None
    existingRecords: List[Dict[str, Any]] = Field(default_factory=list)


class ExtractedCitizenDraft(BaseModel):
    workflowType: str  # JAN_AAVASHYAKTA | GROUND_OBSERVATION | EXISTING_PROJECT_COMPLAINT
    detectedLanguage: str  # mr | hi | en
    title: str
    category: str
    subcategory: str
    description: str
    locationText: Optional[str] = None
    district: Optional[str] = None
    relatedProjectCode: Optional[str] = None
    urgency: str  # LOW | MEDIUM | HIGH
    estimatedPeopleAffected: Optional[int] = None
    missingInformation: List[str] = Field(default_factory=list)
    supportingEvidenceHints: List[str] = Field(default_factory=list)
    requiresConfirmation: bool = True
    responseMessage: str


class ClassificationOutput(BaseModel):
    category: str
    subcategory: str
    responsibleDepartmentCandidate: str
    confidence: float
    explanation: str


class RagSimilarCase(BaseModel):
    referenceId: str
    title: str
    category: str
    district: Optional[str] = None
    similarityScore: float
    vectorScore384d: Optional[float] = None
    embeddingDim: int = 384
    resolutionSummary: Optional[str] = None
    sourceType: str


class DuplicateGroupResult(BaseModel):
    hasPotentialDuplicates: bool
    rootIncidentReference: Optional[str] = None
    relatedReferences: List[str] = Field(default_factory=list)
    similarityExplanation: str
    retainsIndividualRecords: bool = True


class PolicyEvaluationRequest(BaseModel):
    workflowType: str
    category: str
    text: str
    confidence: float = Field(..., ge=0.0, le=1.0)
    evidenceCompleteness: float = Field(default=0.5, ge=0.0, le=1.0)
    requestedAction: str = "ROUTE_FOR_REVIEW"
    highConfidenceThreshold: float = 0.85
    mediumConfidenceThreshold: float = 0.60


class PolicyEvaluationOutput(BaseModel):
    sensitiveCase: bool
    identityProtected: bool
    confidenceBand: str  # HIGH | MEDIUM | LOW
    outcome: str  # ROUTINE_ELIGIBLE | REVIEWER_CONFIRMATION | MANDATORY_HUMAN_REVIEW
    humanReviewRequired: bool
    autoClosePermitted: bool
    autoRejectPermitted: bool
    policyReason: str


class InspectorAssistanceRequest(BaseModel):
    workCode: str
    projectTitle: str
    workCategory: str
    approvedDescription: Optional[str] = None
    reportedProgressPct: float = 0.0
    observedProgressPct: float = 0.0
    observedStage: str
    claimedStage: Optional[str] = None
    siteLatitude: Optional[float] = None
    siteLongitude: Optional[float] = None
    photoLatitude: Optional[float] = None
    photoLongitude: Optional[float] = None
    hasExif: bool = False
    isDuplicatePhotoHash: bool = False
    photoCount: int = 0
    previousInspectionNotes: List[str] = Field(default_factory=list)


class InspectorAssistanceOutput(BaseModel):
    inspectionSummary: str
    claimedVsObservedDiscrepancy: bool
    discrepancySeverity: str  # NONE | MODERATE | HIGH
    missingEvidenceChecklist: List[str]
    metadataDistinction: Dict[str, str]
    reviewerEscalationRecommended: bool
    disclaimer: str


class SlaPredictionRequest(BaseModel):
    referenceId: str
    ageHours: float
    slaDeadlineHours: float = 168.0
    departmentPendingCount: int = 0
    historicalMeanResolutionHours: Optional[float] = None
    historicalSampleCount: int = 0


class SlaPredictionOutput(BaseModel):
    referenceId: str
    remainingHours: float
    delayRisk: str  # LOW | MEDIUM | HIGH | UNAVAILABLE
    predictedBottleneck: Optional[str] = None
    recommendedEscalation: Optional[str] = None
    confidence: Optional[float] = None
    explanation: str


class CitizenIntakeOrchestrationResponse(BaseModel):
    traceId: str
    draft: ExtractedCitizenDraft
    classification: ClassificationOutput
    similarCases: List[RagSimilarCase]
    duplicateAnalysis: DuplicateGroupResult
    policyEvaluation: PolicyEvaluationOutput
    grievancePriorityScore: float
    grievancePriorityFactors: List[str]
    ragEmbeddingDim: int = 384
    ragIndexedCount: int = 0
    intakeEngineMode: str = "DETERMINISTIC_MULTILINGUAL"
