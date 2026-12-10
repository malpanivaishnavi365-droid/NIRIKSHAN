package com.nirikshan.citizen.entity;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "request_reviews")
public class RequestReview {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "request_id", nullable = false)
    private UUID requestId;

    @Column(name = "reviewer_id", length = 150, nullable = false)
    private String reviewerId;

    @Column(name = "reviewer_role", length = 64, nullable = false)
    private String reviewerRole;

    @Column(name = "reviewer_district", length = 100)
    private String reviewerDistrict;

    @Column(name = "decision", length = 64, nullable = false)
    private String decision;

    @Column(name = "eligibility_note", columnDefinition = "TEXT")
    private String eligibilityNote;

    @Column(name = "decision_reason", columnDefinition = "TEXT", nullable = false)
    private String decisionReason;

    @Column(name = "clarification_prompt", columnDefinition = "TEXT")
    private String clarificationPrompt;

    @Column(name = "forwarded_to_authority", length = 200)
    private String forwardedToAuthority;

    @Column(name = "reviewed_at", nullable = false)
    private OffsetDateTime reviewedAt;

    @PrePersist
    protected void onCreate() {
        if (id == null) id = UUID.randomUUID();
        if (reviewedAt == null) reviewedAt = OffsetDateTime.now();
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getRequestId() { return requestId; }
    public void setRequestId(UUID requestId) { this.requestId = requestId; }
    public String getReviewerId() { return reviewerId; }
    public void setReviewerId(String reviewerId) { this.reviewerId = reviewerId; }
    public String getReviewerRole() { return reviewerRole; }
    public void setReviewerRole(String reviewerRole) { this.reviewerRole = reviewerRole; }
    public String getReviewerDistrict() { return reviewerDistrict; }
    public void setReviewerDistrict(String reviewerDistrict) { this.reviewerDistrict = reviewerDistrict; }
    public String getDecision() { return decision; }
    public void setDecision(String decision) { this.decision = decision; }
    public String getEligibilityNote() { return eligibilityNote; }
    public void setEligibilityNote(String eligibilityNote) { this.eligibilityNote = eligibilityNote; }
    public String getDecisionReason() { return decisionReason; }
    public void setDecisionReason(String decisionReason) { this.decisionReason = decisionReason; }
    public String getClarificationPrompt() { return clarificationPrompt; }
    public void setClarificationPrompt(String clarificationPrompt) { this.clarificationPrompt = clarificationPrompt; }
    public String getForwardedToAuthority() { return forwardedToAuthority; }
    public void setForwardedToAuthority(String forwardedToAuthority) { this.forwardedToAuthority = forwardedToAuthority; }
    public OffsetDateTime getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(OffsetDateTime reviewedAt) { this.reviewedAt = reviewedAt; }
}
