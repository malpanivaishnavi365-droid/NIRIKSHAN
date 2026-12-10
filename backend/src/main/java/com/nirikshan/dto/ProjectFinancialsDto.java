package com.nirikshan.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ProjectFinancialsDto(
        BigDecimal estimatedCost,
        BigDecimal sanctionedAmount,
        BigDecimal cumulativeExpenditure,
        BigDecimal reportedPhysicalProgressPct,
        List<SanctionOrderDto> sanctionOrders,
        List<MilestoneBillDto> bills,
        List<PaymentVoucherDto> paymentVouchers
) {}
