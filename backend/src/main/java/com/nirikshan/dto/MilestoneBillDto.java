package com.nirikshan.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record MilestoneBillDto(
        UUID id,
        String billNumber,
        String billType,
        BigDecimal claimedAmount,
        BigDecimal passedAmount,
        BigDecimal claimedMilestonePct,
        LocalDate submissionDate,
        LocalDate approvalDate,
        String status,
        List<BillItemDto> billItems
) {}
