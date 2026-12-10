import { apiClient } from './client';
import { AnalyticsSummaryDto, DistrictAnalyticsDto } from '../types/project';

export const fetchAnalyticsSummary = async (): Promise<AnalyticsSummaryDto> => {
  const response = await apiClient.get<AnalyticsSummaryDto>('/analytics/summary');
  return response.data;
};

export const fetchDistrictAnalytics = async (): Promise<DistrictAnalyticsDto[]> => {
  const response = await apiClient.get<DistrictAnalyticsDto[]>('/analytics/districts');
  return response.data;
};
