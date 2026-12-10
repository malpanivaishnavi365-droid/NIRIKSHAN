package com.nirikshan.citizen.entity;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "citizen_observations")
public class CitizenObservation {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "reference_id", length = 64, nullable = false, unique = true)
    private String referenceId;

    @Column(name = "project_id", nullable = false)
    private UUID projectId;

    @Column(name = "observation_category", length = 64, nullable = false)
    private String observationCategory;

    @Column(name = "description", columnDefinition = "TEXT", nullable = false)
    private String description;

    @Column(name = "citizen_contact_private", length = 150)
    private String citizenContactPrivate;

    @Column(name = "status", length = 64, nullable = false)
    private String status = "SUBMITTED";

    @Column(name = "moderation_status", length = 32, nullable = false)
    private String moderationStatus = "PENDING_MODERATION";

    @Column(name = "reviewer_note_private", columnDefinition = "TEXT")
    private String reviewerNotePrivate;

    @Column(name = "reviewed_by_actor", length = 150)
    private String reviewedByActor;

    @Column(name = "reviewed_at")
    private OffsetDateTime reviewedAt;

    @Column(name = "submitted_at", nullable = false)
    private OffsetDateTime submittedAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        if (id == null) id = UUID.randomUUID();
        OffsetDateTime now = OffsetDateTime.now();
        if (submittedAt == null) submittedAt = now;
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
    public UUID getProjectId() { return projectId; }
    public void setProjectId(UUID projectId) { this.projectId = projectId; }
    public String getObservationCategory() { return observationCategory; }
    public void setObservationCategory(String observationCategory) { this.observationCategory = observationCategory; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getCitizenContactPrivate() { return citizenContactPrivate; }
    public void setCitizenContactPrivate(String citizenContactPrivate) { this.citizenContactPrivate = citizenContactPrivate; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getModerationStatus() { return moderationStatus; }
    public void setModerationStatus(String moderationStatus) { this.moderationStatus = moderationStatus; }
    public String getReviewerNotePrivate() { return reviewerNotePrivate; }
    public void setReviewerNotePrivate(String reviewerNotePrivate) { this.reviewerNotePrivate = reviewerNotePrivate; }
    public String getReviewedByActor() { return reviewedByActor; }
    public void setReviewedByActor(String reviewedByActor) { this.reviewedByActor = reviewedByActor; }
    public OffsetDateTime getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(OffsetDateTime reviewedAt) { this.reviewedAt = reviewedAt; }
    public OffsetDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(OffsetDateTime submittedAt) { this.submittedAt = submittedAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
}
