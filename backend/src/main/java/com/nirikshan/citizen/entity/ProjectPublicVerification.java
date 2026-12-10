package com.nirikshan.citizen.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "project_public_verifications")
public class ProjectPublicVerification {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "project_id", nullable = false, unique = true)
    private UUID projectId;

    @Column(name = "verification_label", length = 64, nullable = false)
    private String verificationLabel;

    @Column(name = "source_system", length = 120, nullable = false)
    private String sourceSystem;

    @Column(name = "last_updated_at", nullable = false)
    private OffsetDateTime lastUpdatedAt;

    @Column(name = "verification_date")
    private LocalDate verificationDate;

    @Column(name = "authorized_inspection_id")
    private UUID authorizedInspectionId;

    @Column(name = "public_summary", columnDefinition = "TEXT")
    private String publicSummary;

    @PrePersist
    protected void onCreate() {
        if (id == null) id = UUID.randomUUID();
        if (lastUpdatedAt == null) lastUpdatedAt = OffsetDateTime.now();
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getProjectId() { return projectId; }
    public void setProjectId(UUID projectId) { this.projectId = projectId; }
    public String getVerificationLabel() { return verificationLabel; }
    public void setVerificationLabel(String verificationLabel) { this.verificationLabel = verificationLabel; }
    public String getSourceSystem() { return sourceSystem; }
    public void setSourceSystem(String sourceSystem) { this.sourceSystem = sourceSystem; }
    public OffsetDateTime getLastUpdatedAt() { return lastUpdatedAt; }
    public void setLastUpdatedAt(OffsetDateTime lastUpdatedAt) { this.lastUpdatedAt = lastUpdatedAt; }
    public LocalDate getVerificationDate() { return verificationDate; }
    public void setVerificationDate(LocalDate verificationDate) { this.verificationDate = verificationDate; }
    public UUID getAuthorizedInspectionId() { return authorizedInspectionId; }
    public void setAuthorizedInspectionId(UUID authorizedInspectionId) { this.authorizedInspectionId = authorizedInspectionId; }
    public String getPublicSummary() { return publicSummary; }
    public void setPublicSummary(String publicSummary) { this.publicSummary = publicSummary; }
}
