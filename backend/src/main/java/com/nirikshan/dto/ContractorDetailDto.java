package com.nirikshan.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ContractorDetailDto(
        UUID id,
        String reportedName,
        String registrationGrade,
        String reportingAgencyName,
        int activeProjectsCount,
        List<ContractorWorkOrderDto> workOrders,
        List<ContractorObservationDto> observations
) {}
