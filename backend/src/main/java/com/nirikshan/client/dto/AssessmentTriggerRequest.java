package com.nirikshan.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.UUID;

/**
 * Request payload for triggering a project assessment.
 * Both fields are optional: triggerType defaults to MANUAL_ASSESSMENT, and correlationId defaults to a generated UUID.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public record AssessmentTriggerRequest(
    @JsonProperty("triggerType")
    String triggerType,

    @JsonProperty("correlationId")
    UUID correlationId
) {
    public AssessmentTriggerRequest() {
        this(null, null);
    }

    public AssessmentTriggerRequest(String triggerType) {
        this(triggerType, null);
    }
}
