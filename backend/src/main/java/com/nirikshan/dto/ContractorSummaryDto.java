package com.nirikshan.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ContractorSummaryDto(
        UUID id,
        String reportedName,
        String registrationGrade,
        String reportingAgencyName
) {}
