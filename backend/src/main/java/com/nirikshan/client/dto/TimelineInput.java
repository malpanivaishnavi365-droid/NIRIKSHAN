package com.nirikshan.client.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDate;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public record TimelineInput(
    @JsonFormat(pattern = "yyyy-MM-dd") LocalDate sanctionDate,
    @JsonFormat(pattern = "yyyy-MM-dd") LocalDate workOrderDate,
    @JsonFormat(pattern = "yyyy-MM-dd") LocalDate stipulatedCompletionDate,
    @JsonFormat(pattern = "yyyy-MM-dd") LocalDate actualCompletionDate,
    @JsonFormat(pattern = "yyyy-MM-dd") LocalDate evaluationDate,
    List<Integer> monsoonMonths
) {}
