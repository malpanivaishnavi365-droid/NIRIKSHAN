package com.nirikshan.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ProjectSummaryDto(
        UUID id,
        String workCode,
        String title,
        String workCategory,
        String district,
        String state,
        String villageTown,
        String blockTehsil,
        BigDecimal estimatedCost,
        BigDecimal sanctionedAmount,
        BigDecimal cumulativeExpenditure,
        BigDecimal reportedPhysicalProgressPct,
        String status,
        LocalDate recommendedDate,
        LocalDate sanctionDate,
        LocalDate stipulatedCompletionDate,
        Double latitude,
        Double longitude,
        LatestAssessmentSummaryDto latestAssessment
) {}
