package com.nirikshan.citizen.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public final class CitizenDtos {

    private CitizenDtos() {}

    public record PublicVerificationInfoDto(
            String verificationLabel,
            String sourceSystem,
            OffsetDateTime lastUpdatedAt,
            LocalDate verificationDate,
            String publicSummary
    ) {}

    public record AssetHandoverPublicDto(
            String assetName,
            String assetType,
            String implementingAgencyName,
            String userAgencyName,
            LocalDate handoverDate,
            String assetRegisterRef,
            String maintenanceAgencyName,
            String maintenanceContactPublic
    ) {}

    public record PublicPhotoDto(
            UUID id,
            String claimedConstructionStage,
            OffsetDateTime capturedAt,
            Double latitude,
            Double longitude,
            Double geodeticDistanceMeters,
            boolean exifGpsAvailable,
            String metadataReliabilityNote,
            String documentReferenceUri
    ) {}

    public record PublicProjectSummaryDto(
            UUID id,
            String workCode,
            String title,
            String description,
            String workCategory,
            String state,
            String district,
            String blockTehsil,
            String villageTown,
            Double latitude,
            Double longitude,
            BigDecimal sanctionedAmount,
            BigDecimal cumulativeExpenditure,
            BigDecimal reportedPhysicalProgressPct,
            String status,
            LocalDate recommendedDate,
            LocalDate sanctionDate,
            LocalDate stipulatedCompletionDate,
            LocalDate actualCompletionDate,
            String implementingAgencyName,
            PublicVerificationInfoDto publicVerification,
            AssetHandoverPublicDto assetHandover,
            List<PublicPhotoDto> photos
    ) {}

    public record CreateCitizenRequestDto(
            @NotBlank @Size(min = 5, max = 300) String title,
            @NotBlank @Size(max = 64) String category,
            @NotBlank @Size(max = 100) String state,
            @NotBlank @Size(max = 100) String district,
            @Size(max = 100) String blockTaluka,
            @Size(max = 150) String gramPanchayat,
            @NotBlank @Size(max = 150) String villageLocality,
            @NotBlank @Size(min = 15, max = 4000) String description,
            @NotBlank @Size(min = 10, max = 2000) String reasonForNeed,
            @Min(1) @Max(5000000) Integer estimatedPeopleAffected,
            @DecimalMin("-90.0") @DecimalMax("90.0") BigDecimal latitude,
            @DecimalMin("-180.0") @DecimalMax("180.0") BigDecimal longitude,
            @Size(max = 150) String citizenNamePrivate,
            @Size(max = 150) String citizenContactPrivate,
            @AssertTrue(message = "Privacy and consent declaration must be accepted.") boolean consentGiven
    ) {}

    public record CitizenRequestCreationResponse(
            String referenceId,
            String trackingToken,
            String status,
            String moderationStatus,
            String disclaimer
    ) {}

    public record PublicAttachmentDto(
            UUID id,
            String attachmentType,
            String originalFilename,
            String mimeType,
            long fileSizeBytes,
            OffsetDateTime uploadedAt
    ) {}

    public record RequestStatusHistoryDto(
            String previousStatus,
            String newStatus,
            String changedByRole,
            String reason,
            OffsetDateTime changedAt
    ) {}

    public record PublicRequestDto(
            UUID id,
            String referenceId,
            String title,
            String category,
            String state,
            String district,
            String blockTaluka,
            String gramPanchayat,
            String villageLocality,
            String description,
            String reasonForNeed,
            Integer estimatedPeopleAffected,
            BigDecimal latitude,
            BigDecimal longitude,
            String status,
            String moderationStatus,
            String eligibilityStatus,
            int supportCount,
            String officialMpRecommendationRef,
            UUID officialSanctionOrderId,
            UUID linkedProjectId,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt,
            List<PublicAttachmentDto> attachments,
            List<RequestStatusHistoryDto> history
    ) {}

    public record SupportRequestPayload(
            @Size(max = 128) String supporterKey
    ) {}

    public record SupportResponseDto(
            String referenceId,
            int supportCount,
            boolean alreadySupported,
            String note
    ) {}

    public record ReviewerDecisionDto(
            @NotBlank String newStatus,
            String moderationStatus,
            String eligibilityStatus,
            @NotBlank @Size(min = 5, max = 2000) String reason,
            String clarificationPrompt,
            String forwardedToAuthority
    ) {}

    public record RequestVerificationInputDto(
            @NotBlank String verificationOutcome,
            @NotBlank @Size(min = 5, max = 2000) String siteNotes,
            BigDecimal verifiedLatitude,
            BigDecimal verifiedLongitude
    ) {}

    public record CreateCitizenObservationDto(
            @NotNull UUID projectId,
            @NotBlank String observationCategory,
            @NotBlank @Size(min = 10, max = 3000) String description,
            @Size(max = 150) String citizenContactPrivate
    ) {}

    public record ObservationCreationResponse(
            String referenceId,
            String trackingToken,
            String status,
            String moderationStatus,
            String disclaimer
    ) {}

    public record ObservationTrackingDto(
            String referenceId,
            UUID projectId,
            String observationCategory,
            String status,
            String moderationStatus,
            OffsetDateTime submittedAt,
            OffsetDateTime updatedAt
    ) {}

    public record ObservationReviewDecisionDto(
            @NotBlank String status,
            @NotBlank String moderationStatus,
            @Size(max = 2000) String reviewerNotePrivate
    ) {}

    public record ReviewerObservationViewDto(
            UUID id,
            String referenceId,
            UUID projectId,
            String observationCategory,
            String description,
            String status,
            String moderationStatus,
            String reviewerNotePrivate,
            String reviewedByActor,
            OffsetDateTime reviewedAt,
            OffsetDateTime submittedAt
    ) {}
}
