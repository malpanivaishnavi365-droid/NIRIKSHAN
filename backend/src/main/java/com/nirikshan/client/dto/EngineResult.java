package com.nirikshan.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.Collections;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record EngineResult(
    String status,
    Double score,
    Double confidence,
    String confidenceNote,
    String limitations,
    List<String> supportingEvidenceRefs,
    List<String> supportingProjectRefs,
    List<String> supportingRecordRefs
) {
    public EngineResult {
        if (supportingEvidenceRefs == null) supportingEvidenceRefs = Collections.emptyList();
        if (supportingProjectRefs == null) supportingProjectRefs = Collections.emptyList();
        if (supportingRecordRefs == null) supportingRecordRefs = Collections.emptyList();
    }
}
