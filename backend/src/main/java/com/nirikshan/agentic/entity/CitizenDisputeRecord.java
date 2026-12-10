package com.nirikshan.agentic.entity;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "citizen_dispute_records")
public class CitizenDisputeRecord {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "dispute_reference_id", length = 64, nullable = false, unique = true)
    private String disputeReferenceId;

    @Column(name = "target_type", length = 32, nullable = false)
    private String targetType;

    @Column(name = "target_reference_id", length = 64, nullable = false)
    private String targetReferenceId;

    @Column(name = "dispute_reason", columnDefinition = "TEXT", nullable = false)
    private String disputeReason;

    @Column(name = "status", length = 32, nullable = false)
    private String status = "OPEN_REOPENED";

    @Column(name = "routed_to_district", length = 100)
    private String routedToDistrict;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "resolved_at")
    private OffsetDateTime resolvedAt;

    @PrePersist
    protected void onCreate() {
        if (id == null) id = UUID.randomUUID();
        if (createdAt == null) createdAt = OffsetDateTime.now();
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public String getDisputeReferenceId() { return disputeReferenceId; }
    public void setDisputeReferenceId(String disputeReferenceId) { this.disputeReferenceId = disputeReferenceId; }
    public String getTargetType() { return targetType; }
    public void setTargetType(String targetType) { this.targetType = targetType; }
    public String getTargetReferenceId() { return targetReferenceId; }
    public void setTargetReferenceId(String targetReferenceId) { this.targetReferenceId = targetReferenceId; }
    public String getDisputeReason() { return disputeReason; }
    public void setDisputeReason(String disputeReason) { this.disputeReason = disputeReason; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getRoutedToDistrict() { return routedToDistrict; }
    public void setRoutedToDistrict(String routedToDistrict) { this.routedToDistrict = routedToDistrict; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
    public OffsetDateTime getResolvedAt() { return resolvedAt; }
    public void setResolvedAt(OffsetDateTime resolvedAt) { this.resolvedAt = resolvedAt; }
}
