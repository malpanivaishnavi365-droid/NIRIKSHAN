import { apiClient } from './client';
import { AssessmentResponse } from '../types/assessment';

export interface AssessmentOptions {
  forceReassessment?: boolean;
  notes?: string;
}

export const runProjectAssessment = async (
  projectId: string,
  options: AssessmentOptions = {}
): Promise<AssessmentResponse> => {
  const response = await apiClient.post<AssessmentResponse>(`/projects/${projectId}/assessments`, options);
  return response.data;
};

export const fetchAssessmentHistory = async (projectId: string): Promise<AssessmentResponse[]> => {
  const response = await apiClient.get<AssessmentResponse[]>(`/projects/${projectId}/assessments`);
  return response.data;
};

export const fetchLatestAssessment = async (projectId: string): Promise<AssessmentResponse> => {
  const response = await apiClient.get<AssessmentResponse>(`/projects/${projectId}/assessments/latest`);
  return response.data;
};
