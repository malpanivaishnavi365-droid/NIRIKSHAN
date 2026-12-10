package com.nirikshan.citizen.entity;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "request_supports", uniqueConstraints = {
    @UniqueConstraint(name = "uq_request_supporter", columnNames = {"request_id", "supporter_fingerprint_hash"})
})
public class RequestSupport {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "request_id", nullable = false)
    private UUID requestId;

    @Column(name = "supporter_fingerprint_hash", length = 64, nullable = false)
    private String supporterFingerprintHash;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (id == null) id = UUID.randomUUID();
        if (createdAt == null) createdAt = OffsetDateTime.now();
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getRequestId() { return requestId; }
    public void setRequestId(UUID requestId) { this.requestId = requestId; }
    public String getSupporterFingerprintHash() { return supporterFingerprintHash; }
    public void setSupporterFingerprintHash(String supporterFingerprintHash) { this.supporterFingerprintHash = supporterFingerprintHash; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
}
