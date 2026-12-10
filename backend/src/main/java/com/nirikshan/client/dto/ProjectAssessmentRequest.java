package com.nirikshan.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.Collections;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public record ProjectAssessmentRequest(
    AssessmentContext assessmentContext,
    ProjectMasterInput projectMaster,
    FinancialsInput financials,
    List<CostAnalysisItemInput> costAnalysisItems,
    List<DuplicateCandidateProjectInput> duplicateCandidateProjects,
    TimelineInput timeline,
    ReportedContractorRecordInput reportedContractorRecord,
    List<PhotoEvidenceInput> photoEvidence,
    List<HistoricalPhotoRecordInput> historicalPhotoRecords
) {
    public ProjectAssessmentRequest {
        if (costAnalysisItems == null) {
            costAnalysisItems = Collections.emptyList();
        }
        if (duplicateCandidateProjects == null) {
            duplicateCandidateProjects = Collections.emptyList();
        }
        if (photoEvidence == null) {
            photoEvidence = Collections.emptyList();
        }
        if (historicalPhotoRecords == null) {
            historicalPhotoRecords = Collections.emptyList();
        }
    }
}
