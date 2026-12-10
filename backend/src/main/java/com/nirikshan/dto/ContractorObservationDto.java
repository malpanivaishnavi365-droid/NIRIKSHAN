package com.nirikshan.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ContractorObservationDto(
        UUID id,
        UUID projectId,
        String observationType,
        String details,
        BigDecimal reportedDelayDays,
        LocalDate recordedDate,
        String reportingOfficerRef
) {}
