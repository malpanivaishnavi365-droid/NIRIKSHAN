import { apiClient } from './client';
import { ContractorDetailDto } from '../types/project';

export const fetchContractorDetail = async (contractorId: string): Promise<ContractorDetailDto> => {
  const response = await apiClient.get<ContractorDetailDto>(`/contractors/${contractorId}`);
  return response.data;
};
