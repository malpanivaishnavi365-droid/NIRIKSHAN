import { apiClient } from './client';
import {
  ProjectSummaryDto,
  ProjectPageResponse,
  ProjectMasterDto,
  ProjectDossierDto,
  ProjectFinancialsDto,
  MeasurementBookDto,
  WorkOrderDto,
  FieldInspectionDto,
  ProjectEvidenceDto,
} from '../types/project';

export interface ProjectListParams {
  page?: number;
  size?: number;
  search?: string;
  district?: string;
  state?: string;
  status?: string;
  workCategory?: string;
  priorityLevel?: string;
}

export const fetchProjects = async (params: ProjectListParams = {}): Promise<ProjectPageResponse<ProjectSummaryDto>> => {
  const response = await apiClient.get<ProjectPageResponse<ProjectSummaryDto>>('/projects', { params });
  return response.data;
};

export const fetchProjectMaster = async (projectId: string): Promise<ProjectMasterDto> => {
  const response = await apiClient.get<ProjectMasterDto>(`/projects/${projectId}`);
  return response.data;
};

export const fetchProjectDossier = async (projectId: string): Promise<ProjectDossierDto> => {
  const response = await apiClient.get<ProjectDossierDto>(`/projects/${projectId}/dossier`);
  return response.data;
};

export const fetchProjectFinancials = async (projectId: string): Promise<ProjectFinancialsDto> => {
  const response = await apiClient.get<ProjectFinancialsDto>(`/projects/${projectId}/financials`);
  return response.data;
};

export const fetchProjectMeasurementBooks = async (projectId: string): Promise<MeasurementBookDto[]> => {
  const response = await apiClient.get<MeasurementBookDto[]>(`/projects/${projectId}/measurement-books`);
  return response.data;
};

export const fetchProjectWorkOrders = async (projectId: string): Promise<WorkOrderDto[]> => {
  const response = await apiClient.get<WorkOrderDto[]>(`/projects/${projectId}/work-orders`);
  return response.data;
};

export const fetchProjectInspections = async (projectId: string): Promise<FieldInspectionDto[]> => {
  const response = await apiClient.get<FieldInspectionDto[]>(`/projects/${projectId}/inspections`);
  return response.data;
};

export const fetchProjectEvidence = async (projectId: string): Promise<ProjectEvidenceDto> => {
  const response = await apiClient.get<ProjectEvidenceDto>(`/projects/${projectId}/evidence`);
  return response.data;
};
