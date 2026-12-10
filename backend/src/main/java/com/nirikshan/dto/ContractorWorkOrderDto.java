package com.nirikshan.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ContractorWorkOrderDto(
        UUID id,
        String workOrderNumber,
        UUID projectId,
        String projectWorkCode,
        String projectTitle,
        BigDecimal awardedAmount,
        LocalDate issueDate
) {}
