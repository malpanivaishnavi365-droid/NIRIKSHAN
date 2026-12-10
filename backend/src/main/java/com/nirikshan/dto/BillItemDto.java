package com.nirikshan.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record BillItemDto(
        UUID id,
        Integer itemSequence,
        String description,
        BigDecimal claimedQuantity,
        BigDecimal rate,
        BigDecimal claimedAmount,
        List<BillMbMappingDto> mbMappings
) {}
