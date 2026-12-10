package com.nirikshan.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record WorkOrderDto(
        UUID id,
        String workOrderNumber,
        LocalDate issueDate,
        BigDecimal awardedAmount,
        LocalDate stipulatedStartDate,
        LocalDate stipulatedCompletionDate,
        String documentReferenceUri,
        ContractorSummaryDto contractor
) {}
