package com.nirikshan.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public record FinancialsInput(
    double sanctionedAmount,
    double cumulativeExpenditure,
    Double latestBillClaimedAmount,
    Double claimedMilestonePct
) {}
