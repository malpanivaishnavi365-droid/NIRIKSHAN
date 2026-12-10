package com.nirikshan.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.nirikshan.client.dto.HistoricalAssessmentResponse;

import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ProjectDossierDto(
        ProjectMasterDto project,
        ProjectFinancialsDto financials,
        List<MeasurementBookDto> measurementBooks,
        List<WorkOrderDto> workOrders,
        List<FieldInspectionDto> inspections,
        ProjectEvidenceDto evidence,
        HistoricalAssessmentResponse latestAssessment
) {}
