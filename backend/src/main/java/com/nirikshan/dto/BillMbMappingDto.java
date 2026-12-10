package com.nirikshan.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record BillMbMappingDto(
        UUID id,
        UUID mbEntryId,
        String folioPageNumber,
        String mbNumber,
        BigDecimal contributingQuantity,
        BigDecimal contributingAmount,
        String reconciliationNotes
) {}
