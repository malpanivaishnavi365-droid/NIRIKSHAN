package com.nirikshan.agentic.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "sla_prediction_records")
public class SlaPredictionRecord {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "target_entity_type", length = 64, nullable = false)
    private String targetEntityType;

    @Column(name = "target_entity_id", nullable = false)
    private UUID targetEntityId;

    @Column(name = "reference_id", length = 64, nullable = false)
    private String referenceId;

    @Column(name = "deadline_at", nullable = false)
    private OffsetDateTime deadlineAt;

    @Column(name = "remaining_hours", nullable = false)
    private long remainingHours;

    @Column(name = "delay_risk", length = 32, nullable = false)
    private String delayRisk;

    @Column(name = "predicted_bottleneck", length = 200)
    private String predictedBottleneck;

    @Column(name = "recommended_escalation", length = 200)
    private String recommendedEscalation;

    @Column(name = "explanation", columnDefinition = "TEXT", nullable = false)
    private String explanation;

    @Column(name = "confidence", precision = 4, scale = 3)
    private BigDecimal confidence;

    @Column(name = "predicted_at", nullable = false)
    private OffsetDateTime predictedAt;

    @PrePersist
    protected void onCreate() {
        if (id == null) id = UUID.randomUUID();
        if (predictedAt == null) predictedAt = OffsetDateTime.now();
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public String getTargetEntityType() { return targetEntityType; }
    public void setTargetEntityType(String targetEntityType) { this.targetEntityType = targetEntityType; }
    public UUID getTargetEntityId() { return targetEntityId; }
    public void setTargetEntityId(UUID targetEntityId) { this.targetEntityId = targetEntityId; }
    public String getReferenceId() { return referenceId; }
    public void setReferenceId(String referenceId) { this.referenceId = referenceId; }
    public OffsetDateTime getDeadlineAt() { return deadlineAt; }
    public void setDeadlineAt(OffsetDateTime deadlineAt) { this.deadlineAt = deadlineAt; }
    public long getRemainingHours() { return remainingHours; }
    public void setRemainingHours(long remainingHours) { this.remainingHours = remainingHours; }
    public String getDelayRisk() { return delayRisk; }
    public void setDelayRisk(String delayRisk) { this.delayRisk = delayRisk; }
    public String getPredictedBottleneck() { return predictedBottleneck; }
    public void setPredictedBottleneck(String predictedBottleneck) { this.predictedBottleneck = predictedBottleneck; }
    public String getRecommendedEscalation() { return recommendedEscalation; }
    public void setRecommendedEscalation(String recommendedEscalation) { this.recommendedEscalation = recommendedEscalation; }
    public String getExplanation() { return explanation; }
    public void setExplanation(String explanation) { this.explanation = explanation; }
    public BigDecimal getConfidence() { return confidence; }
    public void setConfidence(BigDecimal confidence) { this.confidence = confidence; }
    public OffsetDateTime getPredictedAt() { return predictedAt; }
    public void setPredictedAt(OffsetDateTime predictedAt) { this.predictedAt = predictedAt; }
}
