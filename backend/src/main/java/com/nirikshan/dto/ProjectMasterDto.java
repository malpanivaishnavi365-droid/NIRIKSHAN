package com.nirikshan.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ProjectMasterDto(
        UUID id,
        String workCode,
        String title,
        String description,
        String workCategory,
        String district,
        String state,
        String villageTown,
        String blockTehsil,
        LocationDto location,
        BigDecimal estimatedCost,
        BigDecimal sanctionedAmount,
        BigDecimal cumulativeExpenditure,
        BigDecimal reportedPhysicalProgressPct,
        String status,
        LocalDate recommendedDate,
        LocalDate sanctionDate,
        LocalDate workOrderDate,
        LocalDate stipulatedCompletionDate,
        LocalDate actualCompletionDate,
        String constituencyName,
        String constituencyHouseType,
        String mpName,
        String mpHouse,
        String districtAuthorityName,
        String implementingAgencyName,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {}
