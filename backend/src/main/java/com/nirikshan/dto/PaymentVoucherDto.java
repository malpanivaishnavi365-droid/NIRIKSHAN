package com.nirikshan.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record PaymentVoucherDto(
        UUID id,
        UUID billId,
        String voucherNumber,
        LocalDate paymentDate,
        BigDecimal amountPaid,
        String pfmsRefNumber
) {}
