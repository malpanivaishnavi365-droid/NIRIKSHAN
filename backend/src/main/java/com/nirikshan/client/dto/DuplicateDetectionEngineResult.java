package com.nirikshan.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@JsonIgnoreProperties(ignoreUnknown = true)
public record DuplicateDetectionEngineResult(
    String status,
    Double score,
    Double confidence,
    String confidenceNote,
    String limitations,
    List<String> supportingEvidenceRefs,
    List<String> supportingProjectRefs,
    List<String> supportingRecordRefs,
    String engineName,
    String findingCategory,
    String explanation,
    Integer screenedCandidatesCount,
    Double highestRiskScore,
    Double closestDistanceMeters,
    Map<String, Object> observedValues,
    String comparisonBasis,
    String humanVerificationRecommendation,
    List<DuplicateMatchFinding> findings
) {
    public DuplicateDetectionEngineResult {
        if (supportingEvidenceRefs == null) supportingEvidenceRefs = Collections.emptyList();
        if (supportingProjectRefs == null) supportingProjectRefs = Collections.emptyList();
        if (supportingRecordRefs == null) supportingRecordRefs = Collections.emptyList();
        if (findings == null) findings = Collections.emptyList();
    }
}
