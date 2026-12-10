package com.nirikshan.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record AnalyticsSummaryDto(
        long totalProjects,
        BigDecimal totalSanctionedAmount,
        BigDecimal totalCumulativeExpenditure,
        Double averagePhysicalProgressPct,
        Map<String, Long> riskDistribution,
        Map<String, Long> completenessDistribution,
        Map<String, Long> workCategoryDistribution,
        List<DistrictAnalyticsDto> districts
) {}
