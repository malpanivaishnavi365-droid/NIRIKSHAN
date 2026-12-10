// TypeScript definitions for NIRIKSHAN Project Dossier, Financials, Evidence & Analytics

import { PriorityLevel, CompletenessStatus } from './assessment';

export interface LocationDto {
  latitude: number | null;
  longitude: number | null;
  precision?: string | null;
}

export interface LatestAssessmentSummaryDto {
  verificationPriorityScore: number | null;
  priorityLevel: PriorityLevel;
  dataCompletenessIndex: number | null;
  completenessStatus: CompletenessStatus | null;
  assessmentTimestamp: string | null;
  modelVersion: string | null;
}

export interface ProjectSummaryDto {
  id: string;
  workCode: string;
  title: string;
  workCategory: string;
  district: string;
  state: string;
  villageTown?: string | null;
  blockTehsil?: string | null;
  estimatedCost: number | null;
  sanctionedAmount: number | null;
  cumulativeExpenditure: number | null;
  reportedPhysicalProgressPct: number | null;
  status: string;
  recommendedDate?: string | null;
  sanctionDate?: string | null;
  stipulatedCompletionDate?: string | null;
  latitude: number | null;
  longitude: number | null;
  latestAssessment?: LatestAssessmentSummaryDto | null;
}

export interface ProjectPageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  first: boolean;
  last: boolean;
}

export interface ProjectMasterDto {
  id: string;
  workCode: string;
  title: string;
  description?: string | null;
  workCategory: string;
  district: string;
  state: string;
  villageTown?: string | null;
  blockTehsil?: string | null;
  location?: LocationDto | null;
  estimatedCost: number | null;
  sanctionedAmount: number | null;
  cumulativeExpenditure: number | null;
  reportedPhysicalProgressPct: number | null;
  status: string;
  recommendedDate?: string | null;
  sanctionDate?: string | null;
  workOrderDate?: string | null;
  stipulatedCompletionDate?: string | null;
  actualCompletionDate?: string | null;
  constituencyName?: string | null;
  constituencyHouseType?: string | null;
  mpName?: string | null;
  mpHouse?: string | null;
  districtAuthorityName?: string | null;
  implementingAgencyName?: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface SanctionOrderDto {
  id: string;
  orderNumber: string;
  sanctionDate?: string | null;
  sanctionedAmount: number;
  issuingAuthority?: string | null;
  financialYear?: string | null;
}

export interface BillMbMappingDto {
  id: string;
  billItemId: string;
  mbEntryId: string;
  contributingQuantity: number | null;
  contributingAmount: number | null;
  reconciliationNotes?: string | null;
}

export interface BillItemDto {
  id: string;
  itemSequence: number;
  description: string;
  claimedQuantity: number | null;
  rate: number | null;
  claimedAmount: number | null;
  mbMappings: BillMbMappingDto[];
}

export interface MilestoneBillDto {
  id: string;
  billNumber: string;
  billType: string;
  claimedAmount: number | null;
  passedAmount: number | null;
  claimedMilestonePct: number | null;
  submissionDate?: string | null;
  approvalDate?: string | null;
  status: string;
  items: BillItemDto[];
}

export interface PaymentVoucherDto {
  id: string;
  billId?: string | null;
  voucherNumber: string;
  voucherDate?: string | null;
  paymentDate?: string | null;
  amountPaid: number;
  paymentMode?: string | null;
  pfmsRefNumber?: string | null;
  status: string;
}

export interface ProjectFinancialsDto {
  estimatedCost: number | null;
  sanctionedAmount: number | null;
  cumulativeExpenditure: number | null;
  reportedPhysicalProgressPct: number | null;
  sanctionOrders: SanctionOrderDto[];
  bills: MilestoneBillDto[];
  paymentVouchers: PaymentVoucherDto[];
}

export interface MbEntryDto {
  id: string;
  mbId: string;
  entryDate?: string | null;
  folioPageNumber?: string | null;
  itemSequence: number;
  normalizedItemDescription?: string | null;
  claimedRate: number | null;
  totalQuantity: number | null;
  unitOfMeasure?: string | null;
  totalAmount: number | null;
}

export interface MeasurementBookDto {
  id: string;
  mbNumber: string;
  issueDate?: string | null;
  custodianJeRef?: string | null;
  supervisingAeRef?: string | null;
  status: string;
  entries: MbEntryDto[];
}

export interface ContractorWorkOrderDto {
  id: string;
  workOrderNumber: string;
  projectId?: string | null;
  projectCode?: string | null;
  projectTitle?: string | null;
  contractValue: number | null;
  issueDate?: string | null;
}

export interface ContractorObservationDto {
  id: string;
  projectId?: string | null;
  observationType: string;
  observationText?: string | null;
  reportedDelayDays: number | null;
  recordedDate?: string | null;
  recordingOfficerRef?: string | null;
}

export interface ContractorDetailDto {
  id: string;
  reportedName: string;
  registrationGrade?: string | null;
  reportingAgencyName?: string | null;
  activeProjectsCount: number;
  workOrders: ContractorWorkOrderDto[];
  observations: ContractorObservationDto[];
}

export interface WorkOrderDto {
  id: string;
  workOrderNumber: string;
  contractorId?: string | null;
  contractorName?: string | null;
  registrationGrade?: string | null;
  contractValue: number | null;
  issueDate?: string | null;
  stipulatedCompletionDate?: string | null;
  status: string;
}

export interface FieldInspectionDto {
  id: string;
  inspectionDate?: string | null;
  inspectingOfficerRef?: string | null;
  stageIdentified?: string | null;
  estimatedProgressPct: number | null;
  qualityRating?: string | null;
  summaryRemarks?: string | null;
  complianceStatus?: string | null;
}

export interface PhotoEvidenceDto {
  id: string;
  photoUrl: string;
  caption?: string | null;
  capturedAt?: string | null;
  latitude: number | null;
  longitude: number | null;
  stageName?: string | null;
  azimuthDegrees?: number | null;
  hasExif: boolean;
}

export interface EvidenceRecordDto {
  id: string;
  evidenceType: string;
  documentTitle?: string | null;
  fileUrl?: string | null;
  recordedDate?: string | null;
  verificationStatus?: string | null;
  mimeType?: string | null;
}

export interface ProjectEvidenceDto {
  photos: PhotoEvidenceDto[];
  records: EvidenceRecordDto[];
}

export interface ProjectDossierDto {
  project: ProjectMasterDto;
  financials: ProjectFinancialsDto;
  measurementBooks: MeasurementBookDto[];
  workOrders: WorkOrderDto[];
  inspections: FieldInspectionDto[];
  evidence: ProjectEvidenceDto;
  latestAssessment?: import('./assessment').AssessmentResponse | null;
}

export interface DistrictAnalyticsDto {
  district: string;
  state: string;
  totalProjects: number;
  totalSanctionedAmount: number;
  totalExpenditure: number;
  highRiskCount: number;
  moderateRiskCount: number;
  lowRiskCount: number;
  unassessedCount: number;
  averageCompletenessIndex: number;
}

export interface AnalyticsSummaryDto {
  totalProjects: number;
  totalSanctionedAmount: number;
  totalCumulativeExpenditure: number;
  averagePhysicalProgressPct: number;
  riskDistribution: Record<string, number>;
  completenessDistribution: Record<string, number>;
  workCategoryDistribution: Record<string, number>;
  districts: DistrictAnalyticsDto[];
}
