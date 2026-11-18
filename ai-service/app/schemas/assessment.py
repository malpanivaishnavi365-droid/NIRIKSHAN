from datetime import datetime, date
from typing import Any, Dict, List, Optional, Union
from uuid import UUID
from pydantic import BaseModel, Field


# ---------------------------------------------------------------------------
# Request Models (Spring Boot -> FastAPI)
# ---------------------------------------------------------------------------

class Coordinates(BaseModel):
    latitude: float
    longitude: float
    locationPrecision: str = "APPROXIMATE_VILLAGE"  # EXACT_GPS, APPROXIMATE_VILLAGE, BLOCK_LEVEL, DISTRICT_CENTROID


class ProximityThresholds(BaseModel):
    strictPoint: int = 50
    clusterBuffer: int = 100
    neighborhoodBuffer: int = 250


class AssessmentContext(BaseModel):
    projectId: UUID
    workCode: str
    triggerType: str = "SCHEDULED_BATCH"  # RUNNING_BILL_SUBMISSION, MANUAL_TRIGGER, SCHEDULED_BATCH
    modelVersion: str = "1.0.0-synthetic-baseline"


class ProjectMasterInput(BaseModel):
    title: str
    description: Optional[str] = None
    workCategory: str
    district: str
    state: str
    coordinates: Optional[Coordinates] = None
    proximityThresholdsMeters: Optional[ProximityThresholds] = Field(default_factory=ProximityThresholds)


class FinancialsInput(BaseModel):
    sanctionedAmount: float
    cumulativeExpenditure: float = 0.0
    latestBillClaimedAmount: float = 0.0
    claimedMilestonePct: float = 0.0
    latestBillPassedAmount: Optional[float] = None
    latestBillStatus: Optional[str] = None  # SUBMITTED, PASSED, PAID, REJECTED


class PeerGroupStatisticsInput(BaseModel):
    sampleCount: int
    meanRate: float
    stdDevRate: float
    medianRate: float
    p25Rate: float
    p75Rate: float
    ratePeriod: str
    selectionCriteria: str
    confidenceLimitation: str


class CostAnalysisItemInput(BaseModel):
    evidenceRef: str
    sorItemCode: str
    normalizedDescription: str
    specificationGrade: Optional[str] = None
    sorEditionYear: Optional[int] = None
    quantity: float
    unitOfMeasure: str
    claimedRate: float
    region: str
    peerGroupStatistics: Optional[PeerGroupStatisticsInput] = None


class DuplicateCandidateProjectInput(BaseModel):
    candidateProjectId: str
    workCode: str
    title: str
    description: Optional[str] = None
    workCategory: str
    coordinates: Optional[Coordinates] = None
    sanctionYear: Optional[int] = None
    evidenceRefs: List[str] = Field(default_factory=list)


class TimelineInput(BaseModel):
    sanctionDate: Optional[date] = None
    stipulatedCompletionDate: Optional[date] = None
    evaluationDate: date = Field(default_factory=date.today)
    daysElapsed: Optional[int] = None
    totalAllocatedDays: Optional[int] = None


class ReportedContractorRecordInput(BaseModel):
    contractorRef: str
    reportedActiveConcurrentProjects: int = 0
    historicalAverageDelayDays: float = 0.0
    recordedDefectNotices: int = 0


class ExifMetadataInput(BaseModel):
    latitude: Optional[float] = None
    longitude: Optional[float] = None
    captureTimestamp: Optional[datetime] = None


class PhotoEvidenceInput(BaseModel):
    evidenceRef: str
    claimedStage: str  # PRE_CONSTRUCTION, FOUNDATION, SUPERSTRUCTURE, FINISHING, COMPLETED
    pHash: Optional[str] = None
    exif: Optional[ExifMetadataInput] = None
    secureStreamToken: Optional[str] = None


class HistoricalPhotoRecordInput(BaseModel):
    candidateProjectId: str
    workCode: str
    evidenceRef: str
    claimedStage: Optional[str] = None
    pHash: str
    captureTimestamp: Optional[datetime] = None


class ProjectAssessmentRequest(BaseModel):
    assessmentContext: AssessmentContext
    projectMaster: ProjectMasterInput
    financials: FinancialsInput
    costAnalysisItems: List[CostAnalysisItemInput] = Field(default_factory=list)
    duplicateCandidateProjects: List[DuplicateCandidateProjectInput] = Field(default_factory=list)
    timeline: Optional[TimelineInput] = None
    reportedContractorRecord: Optional[ReportedContractorRecordInput] = None
    photoEvidence: List[PhotoEvidenceInput] = Field(default_factory=list)
    historicalPhotoRecords: List[HistoricalPhotoRecordInput] = Field(default_factory=list)


# ---------------------------------------------------------------------------
# Response Models (FastAPI -> Spring Boot)
# ---------------------------------------------------------------------------

class AssessmentSummary(BaseModel):
    projectId: UUID
    verificationPriorityScore: Optional[float] = None  # None/null when no engines evaluated
    priorityLevel: str  # NOT_EVALUATED, LOW, MODERATE, HIGH, CRITICAL
    dataCompletenessIndex: Optional[float] = None  # 0.0 to 1.0 (null when NOT_ASSESSED)
    completenessStatus: str  # COMPLETE_EVALUATION, INSUFFICIENT_EVIDENCE_FIELD_VERIFICATION_RECOMMENDED, NOT_ASSESSED
    evaluatedAt: datetime
    modelVersion: str
    disclaimer: str = (
        "Illustrative synthetic assessment. Verification priority recommendation only; "
        "not a finding of fraud or guilt."
    )


class EngineResult(BaseModel):
    status: str  # EVALUATED, UNAVAILABLE, INSUFFICIENT_DATA, FAILED
    score: Optional[float] = None  # 0.0 - 100.0 (null if not EVALUATED)
    confidence: Optional[float] = None  # Heuristic confidence
    confidenceNote: Optional[str] = "Illustrative/heuristic confidence estimate for synthetic testing."
    limitations: Optional[str] = None
    supportingEvidenceRefs: List[str] = Field(default_factory=list)
    supportingProjectRefs: List[str] = Field(default_factory=list)
    supportingRecordRefs: List[str] = Field(default_factory=list)


class CostFinding(BaseModel):
    evidenceRef: str
    itemCode: str
    category: str  # NORMAL_COST_ALIGNMENT, ELEVATED_UNIT_RATE, SUB_BASELINE_UNIT_RATE, COST_EXCEEDS_SANCTION, INSUFFICIENT_PEER_DATA
    explanation: str
    observedRate: float
    cohortMeanRate: Optional[float] = None
    cohortStdDev: Optional[float] = None
    zScore: Optional[float] = None
    deviationPct: Optional[float] = None
    quantity: float = 0.0
    unitOfMeasure: str = ""
    computedAmount: float = 0.0
    comparisonBasis: str = ""
    verificationRecommendation: str = ""


class CostAnomalyEngineResult(EngineResult):
    engineName: str = "Cost Anomaly Detection Engine"
    findingCategory: Optional[str] = None
    explanation: Optional[str] = None
    observedValues: Optional[Dict[str, Any]] = None
    comparisonBasis: Optional[str] = None
    humanVerificationRecommendation: Optional[str] = None
    findings: List[CostFinding] = Field(default_factory=list)


class DelayFinding(BaseModel):
    category: str  # ON_SCHEDULE, MODERATE_SCHEDULE_RISK, SCHEDULE_SLIPPAGE_RISK, CRITICAL_DELAY_OVERDUE, INSUFFICIENT_SCHEDULE_DATA, INVALID_DATE_SEQUENCE
    explanation: str
    daysElapsed: Optional[int] = None
    totalAllocatedDays: Optional[int] = None
    scheduleProgressRatio: Optional[float] = None
    observedMilestonePct: Optional[float] = None
    slippageDaysEstimate: Optional[float] = None
    contractorActiveWorkload: Optional[int] = None
    contractorPastDelayAvgDays: Optional[float] = None
    verificationRecommendation: str = ""


class DelayPredictionEngineResult(EngineResult):
    engineName: str = "Delay Prediction Engine"
    findingCategory: Optional[str] = None
    explanation: Optional[str] = None
    observedValues: Optional[Dict[str, Any]] = None
    comparisonBasis: Optional[str] = None
    humanVerificationRecommendation: Optional[str] = None
    findings: List[DelayFinding] = Field(default_factory=list)


class ProgressExpenditureFinding(BaseModel):
    category: str  # PROGRESS_SPEND_ALIGNED, EXPENDITURE_LEADS_PROGRESS, PROGRESS_LEADS_EXPENDITURE, MB_EXCEEDS_SANCTION, BILL_EXCEEDS_MB, EXPENDITURE_EXCEEDS_SANCTION, INSUFFICIENT_FINANCIAL_DATA, INVALID_NUMERICAL_INPUT
    explanation: str
    sanctionedAmount: float
    cumulativeExpenditure: float
    expenditureRatio: Optional[float] = None
    claimedMilestonePct: Optional[float] = None
    progressRatio: Optional[float] = None
    divergenceIndex: Optional[float] = None
    totalMbValue: Optional[float] = None
    latestBillClaimed: Optional[float] = None
    latestBillPassed: Optional[float] = None
    verificationRecommendation: str = ""


class ProgressExpenditureEngineResult(EngineResult):
    engineName: str = "Progress-Expenditure Consistency Engine"
    findingCategory: Optional[str] = None
    explanation: Optional[str] = None
    divergenceIndex: Optional[float] = None
    observedValues: Optional[Dict[str, Any]] = None
    comparisonBasis: Optional[str] = None
    humanVerificationRecommendation: Optional[str] = None
    findings: List[ProgressExpenditureFinding] = Field(default_factory=list)


class DuplicateMatchFinding(BaseModel):
    candidateProjectId: str
    workCode: str
    candidateTitle: str
    candidateCategory: str
    spatialDistanceMeters: Optional[float] = None
    spatialProximityBand: str  # STRICT_POINT, CLUSTER_BUFFER, NEIGHBORHOOD_BUFFER, OUT_OF_PROXIMITY, UNKNOWN_COORDINATES
    textualSimilarityScore: Optional[float] = None
    categoryMatch: bool = True
    matchCategory: str  # POTENTIAL_DUPLICATE_SCOPE, SPATIAL_CLUSTER_DIFFERENT_SCOPE, SPATIAL_PROXIMITY_UNVERIFIED_SCOPE, TEXTUAL_SIMILARITY_UNVERIFIED_LOCATION, TEXTUAL_SIMILARITY_DISPERSED, DISTINCT_WORKS, INSUFFICIENT_COMPARISON_DATA
    matchRiskScore: Optional[float] = None
    explanation: str
    humanVerificationRecommendation: str


class DuplicateDetectionEngineResult(EngineResult):
    engineName: str = "Duplicate Project Detection Engine"
    findingCategory: Optional[str] = None
    explanation: Optional[str] = None
    screenedCandidatesCount: int = 0
    highestRiskScore: Optional[float] = None
    closestDistanceMeters: Optional[float] = None
    observedValues: Optional[Dict[str, Any]] = None
    comparisonBasis: Optional[str] = None
    humanVerificationRecommendation: Optional[str] = None
    findings: List[DuplicateMatchFinding] = Field(default_factory=list)


class VisualFinding(BaseModel):
    evidenceRef: str
    category: str  # GEOTAG_VERIFIED_ON_SITE, GEOTAG_PERIPHERY_WARNING, GEOTAG_OUT_OF_TOLERANCE, GEOTAG_UNAVAILABLE, BASELINE_OR_PRE_SANCTION_PHOTO, FUTURE_TIMESTAMP_ANOMALY, POTENTIAL_IMAGE_REUSE_CANDIDATE, METADATA_UNAVAILABLE, STAGE_PROGRESS_ALIGNED, REPORTED_STAGE_DEFICIT, REPORTED_STAGE_LEADS_PROGRESS, STAGE_INFORMATION_UNAVAILABLE, INSUFFICIENT_PHOTO_EVIDENCE
    explanation: str
    claimedStage: Optional[str] = None
    claimedMilestonePct: Optional[float] = None
    spatialDistanceMeters: Optional[float] = None
    pHashHammingDistance: Optional[int] = None
    collisionEvidenceRef: Optional[str] = None
    collisionProjectId: Optional[str] = None
    captureTimestamp: Optional[str] = None
    humanVerificationRecommendation: str = ""


class VisualEvidenceEngineResult(EngineResult):
    engineName: str = "Photo Metadata & Reported-Stage Consistency Engine"
    findingCategory: Optional[str] = None
    explanation: Optional[str] = None
    trackAMetadataDiscrepancyScore: Optional[float] = None
    trackBStageDiscrepancyScore: Optional[float] = None
    # Legacy fields preserved with documented risk directionality (higher = higher discrepancy / verification priority risk)
    trackAMetadataConsistencyScore: Optional[float] = None
    trackBStageClassificationScore: Optional[float] = None
    observedValues: Optional[Dict[str, Any]] = None
    comparisonBasis: Optional[str] = None
    humanVerificationRecommendation: Optional[str] = None
    findings: List[VisualFinding] = Field(default_factory=list)


class EngineResultsCollection(BaseModel):
    costAnomaly: Union[CostAnomalyEngineResult, EngineResult]
    duplicateRisk: Union[DuplicateDetectionEngineResult, EngineResult]
    delayRisk: Union[DelayPredictionEngineResult, EngineResult]
    progressSpendDivergence: Union[ProgressExpenditureEngineResult, EngineResult]
    visualEvidence: VisualEvidenceEngineResult


class CrossEvidenceTriangulation(BaseModel):
    isMbExpenditureSynchronized: Optional[bool] = None
    isVisualStageConsistent: Optional[bool] = None
    isGeotagWithinTolerance: Optional[bool] = None
    duplicateSpatialFound: Optional[bool] = None


class PrimaryRiskDriver(BaseModel):
    factor: str
    impact: str
    description: str
    supportingEvidenceRefs: List[str] = Field(default_factory=list)
    supportingProjectRefs: List[str] = Field(default_factory=list)
    supportingRecordRefs: List[str] = Field(default_factory=list)


class SuggestedFieldCheckpoint(BaseModel):
    checkpoint: str
    targetEvidenceRef: Optional[str] = None


class ExplainabilityReport(BaseModel):
    primaryRiskDrivers: List[PrimaryRiskDriver] = Field(default_factory=list)
    suggestedFieldCheckpoints: List[SuggestedFieldCheckpoint] = Field(default_factory=list)


class ProjectAssessmentResponse(BaseModel):
    assessmentSummary: AssessmentSummary
    engineResults: EngineResultsCollection
    crossEvidenceTriangulation: CrossEvidenceTriangulation
    explainability: ExplainabilityReport
