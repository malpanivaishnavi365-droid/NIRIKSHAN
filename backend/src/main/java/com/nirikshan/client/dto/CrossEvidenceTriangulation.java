package com.nirikshan.client.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Cross-evidence triangulation markers evaluating multi-engine plausibility and consistency.
 *
 * Distinguishes canonical Python AI microservice properties and conceptual domain properties:
 * - isMbExpenditureSynchronized: whether physical MB progress and expenditure align
 * - isVisualStageConsistent: whether visual classification matches claimed milestone stage
 * - isGeotagWithinTolerance: whether photo GPS coordinates are within 100m site buffer
 * - duplicateSpatialFound: whether geographic proximity candidates exist
 *
 * Conceptual / domain properties:
 * - costDelayPlausible: independent plausibility flag (not derived from MB synchronization)
 * - progressPhotoConsistent: independent progress photo consistency
 * - duplicateBoundarySuspicious: independent boundary suspicion (not inferred from spatial proximity alone)
 * - contractorOvercommitted: contractor concurrency overload flag (null when uncomputed)
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record CrossEvidenceTriangulation(
    @JsonProperty("isMbExpenditureSynchronized")
    @JsonAlias({"is_mb_expenditure_synchronized"})
    Boolean isMbExpenditureSynchronized,

    @JsonProperty("isVisualStageConsistent")
    @JsonAlias({"is_visual_stage_consistent"})
    Boolean isVisualStageConsistent,

    @JsonProperty("isGeotagWithinTolerance")
    @JsonAlias({"is_geotag_within_tolerance"})
    Boolean isGeotagWithinTolerance,

    @JsonProperty("duplicateSpatialFound")
    @JsonAlias({"duplicate_spatial_found"})
    Boolean duplicateSpatialFound,

    @JsonProperty("costDelayPlausible")
    @JsonAlias({"cost_delay_plausible"})
    Boolean costDelayPlausible,

    @JsonProperty("progressPhotoConsistent")
    @JsonAlias({"progress_photo_consistent"})
    Boolean progressPhotoConsistent,

    @JsonProperty("duplicateBoundarySuspicious")
    @JsonAlias({"duplicate_boundary_suspicious"})
    Boolean duplicateBoundarySuspicious,

    @JsonProperty("contractorOvercommitted")
    @JsonAlias({"contractor_overcommitted"})
    Boolean contractorOvercommitted
) {
    /**
     * Backward-compatible 4-arg constructor for canonical Python response.
     * Conceptual domain properties default to null (no derivation or inference).
     */
    public CrossEvidenceTriangulation(
            Boolean isMbExpenditureSynchronized,
            Boolean isVisualStageConsistent,
            Boolean isGeotagWithinTolerance,
            Boolean duplicateSpatialFound) {
        this(isMbExpenditureSynchronized, isVisualStageConsistent, isGeotagWithinTolerance, duplicateSpatialFound,
             null, null, null, null);
    }

    /**
     * Backward-compatible 5-arg constructor.
     */
    public CrossEvidenceTriangulation(
            Boolean isMbExpenditureSynchronized,
            Boolean isVisualStageConsistent,
            Boolean isGeotagWithinTolerance,
            Boolean duplicateSpatialFound,
            Boolean contractorOvercommitted) {
        this(isMbExpenditureSynchronized, isVisualStageConsistent, isGeotagWithinTolerance, duplicateSpatialFound,
             null, null, null, contractorOvercommitted);
    }
}
