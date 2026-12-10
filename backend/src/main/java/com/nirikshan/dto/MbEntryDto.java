package com.nirikshan.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record MbEntryDto(
        UUID id,
        UUID measurementBookId,
        String folioPageNumber,
        LocalDate entryDate,
        String itemCode,
        String itemDescription,
        String specificationGrade,
        BigDecimal totalQuantity,
        String unitOfMeasure,
        BigDecimal claimedRate,
        BigDecimal totalAmount,
        Boolean signedByJe,
        Boolean checkedByAe
) {}
