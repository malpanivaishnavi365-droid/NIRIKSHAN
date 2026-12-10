package com.nirikshan.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record SanctionOrderDto(
        UUID id,
        String asNumber,
        LocalDate asDate,
        String fsNumber,
        LocalDate fsDate,
        BigDecimal sanctionedAmount,
        Integer stipulatedMonths,
        String districtAuthorityName
) {}
