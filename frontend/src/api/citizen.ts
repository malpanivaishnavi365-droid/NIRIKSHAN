import { apiClient } from './client';

export interface PublicVerificationInfo {
  verificationLabel: 'AGENCY_REPORTED' | 'PAYMENT_RELEASED' | 'FIELD_VERIFIED' | 'VERIFICATION_PENDING' | 'VERIFICATION_UNAVAILABLE' | string;
  sourceSystem: string;
  lastUpdatedAt?: string | null;
  verificationDate?: string | null;
  publicSummary?: string | null;
}

export interface AssetHandoverPublic {
  assetName?: string | null;
  assetType?: string | null;
  implementingAgencyName?: string | null;
  userAgencyName?: string | null;
  handoverDate?: string | null;
  assetRegisterRef?: string | null;
  maintenanceAgencyName?: string | null;
  maintenanceContactPublic?: string | null;
}

export interface CreateCitizenRequestPayload {
  title: string;
  category: string;
  state: string;
  district: string;
  blockTaluka?: string;
  gramPanchayat?: string;
  villageLocality: string;
  description: string;
  reasonForNeed: string;
  estimatedPeopleAffected?: number;
  latitude?: number;
  longitude?: number;
  citizenNamePrivate?: string;
  citizenContactPrivate?: string;
  consentGiven: boolean;
}

export interface CitizenRequestCreationResponse {
  referenceId: string;
  trackingToken: string;
  status: string;
  moderationStatus: string;
  disclaimer: string;
}

export interface PublicRequestItem {
  id: string;
  referenceId: string;
  title: string;
  category: string;
  state: string;
  district: string;
  blockTaluka?: string | null;
  gramPanchayat?: string | null;
  villageLocality: string;
  description: string;
  reasonForNeed: string;
  estimatedPeopleAffected?: number | null;
  latitude?: number | null;
  longitude?: number | null;
  status: string;
  moderationStatus: string;
  eligibilityStatus: string;
  supportCount: number;
  officialMpRecommendationRef?: string | null;
  officialSanctionOrderId?: string | null;
  linkedProjectId?: string | null;
  createdAt: string;
  updatedAt: string;
  attachments: {
    id: string;
    attachmentType: string;
    originalFilename: string;
    mimeType: string;
    fileSizeBytes: number;
    uploadedAt: string;
  }[];
  history: {
    previousStatus?: string | null;
    newStatus: string;
    changedByRole: string;
    reason?: string | null;
    changedAt: string;
  }[];
}

export interface SupportResponse {
  referenceId: string;
  supportCount: number;
  alreadySupported: boolean;
  note: string;
}

export interface CreateCitizenObservationPayload {
  projectId: string;
  observationCategory: string;
  description: string;
  citizenContactPrivate?: string;
}

export interface ObservationCreationResponse {
  referenceId: string;
  trackingToken: string;
  status: string;
  moderationStatus: string;
  disclaimer: string;
}

export interface ObservationTrackingItem {
  referenceId: string;
  projectId: string;
  observationCategory: string;
  status: string;
  moderationStatus: string;
  submittedAt: string;
  updatedAt: string;
}

export interface ReviewerObservationItem {
  id: string;
  referenceId: string;
  projectId: string;
  observationCategory: string;
  description: string;
  status: string;
  moderationStatus: string;
  reviewerNotePrivate?: string | null;
  reviewedByActor?: string | null;
  reviewedAt?: string | null;
  submittedAt: string;
}

export const fetchPublicProjectsApi = async (params?: {
  district?: string;
  category?: string;
  status?: string;
  search?: string;
  page?: number;
  size?: number;
}): Promise<{ content: any[]; totalElements: number }> => {
  const res = await apiClient.get('/public/projects', { params });
  return res.data;
};

export const submitCitizenRequest = async (payload: CreateCitizenRequestPayload): Promise<CitizenRequestCreationResponse> => {
  const res = await apiClient.post<CitizenRequestCreationResponse>('/public/requests', payload);
  return res.data;
};

export const fetchPublicRequests = async (params?: {
  district?: string;
  category?: string;
  status?: string;
  page?: number;
  size?: number;
}): Promise<{ content: PublicRequestItem[]; totalElements: number }> => {
  const res = await apiClient.get('/public/requests', { params });
  return res.data;
};

export const trackCitizenRequest = async (referenceId: string, token: string): Promise<PublicRequestItem> => {
  const res = await apiClient.get<PublicRequestItem>(`/public/requests/track/${encodeURIComponent(referenceId)}`, {
    headers: { 'X-Tracking-Token': token },
  });
  return res.data;
};

export const supportCitizenRequest = async (referenceId: string, supporterKey?: string): Promise<SupportResponse> => {
  const res = await apiClient.post<SupportResponse>(`/public/requests/${encodeURIComponent(referenceId)}/support`, {
    supporterKey,
  });
  return res.data;
};

export const submitCitizenObservation = async (
  payload: CreateCitizenObservationPayload
): Promise<ObservationCreationResponse> => {
  const res = await apiClient.post<ObservationCreationResponse>('/public/observations', payload);
  return res.data;
};

export const trackCitizenObservation = async (referenceId: string): Promise<ObservationTrackingItem> => {
  const res = await apiClient.get<ObservationTrackingItem>(
    `/public/observations/track/${encodeURIComponent(referenceId)}`
  );
  return res.data;
};

export const fetchReviewerRequests = async (status?: string): Promise<{ content: PublicRequestItem[] }> => {
  const res = await apiClient.get('/reviewer/citizen/requests', { params: { status } });
  return res.data;
};

export const submitReviewerRequestDecision = async (
  requestId: string,
  payload: {
    newStatus: string;
    moderationStatus?: string;
    eligibilityStatus?: string;
    reason: string;
    clarificationPrompt?: string;
    forwardedToAuthority?: string;
  }
): Promise<PublicRequestItem> => {
  const res = await apiClient.post<PublicRequestItem>(`/reviewer/citizen/requests/${requestId}/decision`, payload);
  return res.data;
};

export const fetchReviewerObservations = async (status?: string): Promise<{ content: ReviewerObservationItem[] }> => {
  const res = await apiClient.get('/reviewer/citizen/observations', { params: { status } });
  return res.data;
};

export const submitReviewerObservationDecision = async (
  observationId: string,
  payload: {
    status: string;
    moderationStatus: string;
    reviewerNotePrivate?: string;
  }
): Promise<ReviewerObservationItem> => {
  const res = await apiClient.post<ReviewerObservationItem>(
    `/reviewer/citizen/observations/${observationId}/decision`,
    payload
  );
  return res.data;
};
