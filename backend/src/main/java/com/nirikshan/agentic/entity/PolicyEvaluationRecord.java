package com.nirikshan.agentic.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "policy_evaluation_records")
public class PolicyEvaluationRecord {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "target_entity_type", length = 64, nullable = false)
    private String targetEntityType;

    @Column(name = "target_entity_id", nullable = false)
    private UUID targetEntityId;

    @Column(name = "category", length = 64, nullable = false)
    private String category;

    @Column(name = "confidence", precision = 4, scale = 3, nullable = false)
    private BigDecimal confidence;

    @Column(name = "confidence_band", length = 32, nullable = false)
    private String confidenceBand;

    @Column(name = "sensitive_case", nullable = false)
    private boolean sensitiveCase;

    @Column(name = "identity_protected", nullable = false)
    private boolean identityProtected = true;

    @Column(name = "evidence_completeness", precision = 4, scale = 3, nullable = false)
    private BigDecimal evidenceCompleteness = BigDecimal.ZERO;

    @Column(name = "outcome", length = 64, nullable = false)
    private String outcome;

    @Column(name = "policy_reason", columnDefinition = "TEXT", nullable = false)
    private String policyReason;

    @Column(name = "human_review_required", nullable = false)
    private boolean humanReviewRequired = true;

    @Column(name = "evaluated_at", nullable = false)
    private OffsetDateTime evaluatedAt;

    @PrePersist
    protected void onCreate() {
        if (id == null) id = UUID.randomUUID();
        if (evaluatedAt == null) evaluatedAt = OffsetDateTime.now();
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public String getTargetEntityType() { return targetEntityType; }
    public void setTargetEntityType(String targetEntityType) { this.targetEntityType = targetEntityType; }
    public UUID getTargetEntityId() { return targetEntityId; }
    public void setTargetEntityId(UUID targetEntityId) { this.targetEntityId = targetEntityId; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public BigDecimal getConfidence() { return confidence; }
    public void setConfidence(BigDecimal confidence) { this.confidence = confidence; }
    public String getConfidenceBand() { return confidenceBand; }
    public void setConfidenceBand(String confidenceBand) { this.confidenceBand = confidenceBand; }
    public boolean isSensitiveCase() { return sensitiveCase; }
    public void setSensitiveCase(boolean sensitiveCase) { this.sensitiveCase = sensitiveCase; }
    public boolean isIdentityProtected() { return identityProtected; }
    public void setIdentityProtected(boolean identityProtected) { this.identityProtected = identityProtected; }
    public BigDecimal getEvidenceCompleteness() { return evidenceCompleteness; }
    public void setEvidenceCompleteness(BigDecimal evidenceCompleteness) { this.evidenceCompleteness = evidenceCompleteness; }
    public String getOutcome() { return outcome; }
    public void setOutcome(String outcome) { this.outcome = outcome; }
    public String getPolicyReason() { return policyReason; }
    public void setPolicyReason(String policyReason) { this.policyReason = policyReason; }
    public boolean isHumanReviewRequired() { return humanReviewRequired; }
    public void setHumanReviewRequired(boolean humanReviewRequired) { this.humanReviewRequired = humanReviewRequired; }
    public OffsetDateTime getEvaluatedAt() { return evaluatedAt; }
    public void setEvaluatedAt(OffsetDateTime evaluatedAt) { this.evaluatedAt = evaluatedAt; }
}
