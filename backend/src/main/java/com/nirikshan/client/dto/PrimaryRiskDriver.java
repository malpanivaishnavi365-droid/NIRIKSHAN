package com.nirikshan.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.Collections;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record PrimaryRiskDriver(
    String factor,
    String impact,
    String description,
    List<String> supportingEvidenceRefs,
    List<String> supportingProjectRefs,
    List<String> supportingRecordRefs
) {
    public PrimaryRiskDriver {
        if (supportingEvidenceRefs == null) supportingEvidenceRefs = Collections.emptyList();
        if (supportingProjectRefs == null) supportingProjectRefs = Collections.emptyList();
        if (supportingRecordRefs == null) supportingRecordRefs = Collections.emptyList();
    }
}
