package com.nirikshan.citizen.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "citizen_development_requests")
public class CitizenDevelopmentRequest {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "reference_id", length = 64, nullable = false, unique = true)
    private String referenceId;

    @Column(name = "tracking_token_hash", length = 64, nullable = false)
    private String trackingTokenHash;

    @Column(name = "title", length = 300, nullable = false)
    private String title;

    @Column(name = "category", length = 64, nullable = false)
    private String category;

    @Column(name = "state", length = 100, nullable = false)
    private String state;

    @Column(name = "district", length = 100, nullable = false)
    private String district;

    @Column(name = "block_taluka", length = 100)
    private String blockTaluka;

    @Column(name = "gram_panchayat", length = 150)
    private String gramPanchayat;

    @Column(name = "village_locality", length = 150, nullable = false)
    private String villageLocality;

    @Column(name = "description", columnDefinition = "TEXT", nullable = false)
    private String description;

    @Column(name = "reason_for_need", columnDefinition = "TEXT", nullable = false)
    private String reasonForNeed;

    @Column(name = "estimated_people_affected")
    private Integer estimatedPeopleAffected;

    @Column(name = "latitude", precision = 9, scale = 6)
    private BigDecimal latitude;

    @Column(name = "longitude", precision = 9, scale = 6)
    private BigDecimal longitude;

    @Column(name = "citizen_name_private", length = 150)
    private String citizenNamePrivate;

    @Column(name = "citizen_contact_private", length = 150)
    private String citizenContactPrivate;

    @Column(name = "consent_given", nullable = false)
    private boolean consentGiven = false;

    @Column(name = "status", length = 64, nullable = false)
    private String status = "SUBMITTED";

    @Column(name = "moderation_status", length = 32, nullable = false)
    private String moderationStatus = "PENDING_MODERATION";

    @Column(name = "eligibility_status", length = 64, nullable = false)
    private String eligibilityStatus = "NOT_ASSESSED";

    @Column(name = "support_count", nullable = false)
    private int supportCount = 0;

    @Column(name = "official_mp_recommendation_ref", length = 120)
    private String officialMpRecommendationRef;

    @Column(name = "official_sanction_order_id")
    private UUID officialSanctionOrderId;

    @Column(name = "linked_project_id")
    private UUID linkedProjectId;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        if (id == null) id = UUID.randomUUID();
        OffsetDateTime now = OffsetDateTime.now();
        if (createdAt == null) createdAt = now;
        if (updatedAt == null) updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = OffsetDateTime.now();
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public String getReferenceId() { return referenceId; }
    public void setReferenceId(String referenceId) { this.referenceId = referenceId; }
    public String getTrackingTokenHash() { return trackingTokenHash; }
    public void setTrackingTokenHash(String trackingTokenHash) { this.trackingTokenHash = trackingTokenHash; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getState() { return state; }
    public void setState(String state) { this.state = state; }
    public String getDistrict() { return district; }
    public void setDistrict(String district) { this.district = district; }
    public String getBlockTaluka() { return blockTaluka; }
    public void setBlockTaluka(String blockTaluka) { this.blockTaluka = blockTaluka; }
    public String getGramPanchayat() { return gramPanchayat; }
    public void setGramPanchayat(String gramPanchayat) { this.gramPanchayat = gramPanchayat; }
    public String getVillageLocality() { return villageLocality; }
    public void setVillageLocality(String villageLocality) { this.villageLocality = villageLocality; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getReasonForNeed() { return reasonForNeed; }
    public void setReasonForNeed(String reasonForNeed) { this.reasonForNeed = reasonForNeed; }
    public Integer getEstimatedPeopleAffected() { return estimatedPeopleAffected; }
    public void setEstimatedPeopleAffected(Integer estimatedPeopleAffected) { this.estimatedPeopleAffected = estimatedPeopleAffected; }
    public BigDecimal getLatitude() { return latitude; }
    public void setLatitude(BigDecimal latitude) { this.latitude = latitude; }
    public BigDecimal getLongitude() { return longitude; }
    public void setLongitude(BigDecimal longitude) { this.longitude = longitude; }
    public String getCitizenNamePrivate() { return citizenNamePrivate; }
    public void setCitizenNamePrivate(String citizenNamePrivate) { this.citizenNamePrivate = citizenNamePrivate; }
    public String getCitizenContactPrivate() { return citizenContactPrivate; }
    public void setCitizenContactPrivate(String citizenContactPrivate) { this.citizenContactPrivate = citizenContactPrivate; }
    public boolean isConsentGiven() { return consentGiven; }
    public void setConsentGiven(boolean consentGiven) { this.consentGiven = consentGiven; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getModerationStatus() { return moderationStatus; }
    public void setModerationStatus(String moderationStatus) { this.moderationStatus = moderationStatus; }
    public String getEligibilityStatus() { return eligibilityStatus; }
    public void setEligibilityStatus(String eligibilityStatus) { this.eligibilityStatus = eligibilityStatus; }
    public int getSupportCount() { return supportCount; }
    public void setSupportCount(int supportCount) { this.supportCount = supportCount; }
    public String getOfficialMpRecommendationRef() { return officialMpRecommendationRef; }
    public void setOfficialMpRecommendationRef(String officialMpRecommendationRef) { this.officialMpRecommendationRef = officialMpRecommendationRef; }
    public UUID getOfficialSanctionOrderId() { return officialSanctionOrderId; }
    public void setOfficialSanctionOrderId(UUID officialSanctionOrderId) { this.officialSanctionOrderId = officialSanctionOrderId; }
    public UUID getLinkedProjectId() { return linkedProjectId; }
    public void setLinkedProjectId(UUID linkedProjectId) { this.linkedProjectId = linkedProjectId; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
}
