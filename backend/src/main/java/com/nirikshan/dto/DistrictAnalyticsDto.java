package com.nirikshan.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record DistrictAnalyticsDto(
        String district,
        String state,
        long totalProjects,
        BigDecimal totalSanctionedAmount,
        BigDecimal totalExpenditure,
        long highRiskCount,
        long moderateRiskCount,
        long lowRiskCount,
        long unassessedCount,
        Double averageCompletenessIndex
) {}
