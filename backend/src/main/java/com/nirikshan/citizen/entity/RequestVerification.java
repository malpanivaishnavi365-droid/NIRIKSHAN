package com.nirikshan.citizen.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "request_verifications")
public class RequestVerification {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "request_id", nullable = false)
    private UUID requestId;

    @Column(name = "verifier_id", length = 150, nullable = false)
    private String verifierId;

    @Column(name = "verifier_role", length = 64, nullable = false)
    private String verifierRole;

    @Column(name = "verification_outcome", length = 64, nullable = false)
    private String verificationOutcome;

    @Column(name = "site_notes", columnDefinition = "TEXT", nullable = false)
    private String siteNotes;

    @Column(name = "verified_latitude", precision = 9, scale = 6)
    private BigDecimal verifiedLatitude;

    @Column(name = "verified_longitude", precision = 9, scale = 6)
    private BigDecimal verifiedLongitude;

    @Column(name = "verified_at", nullable = false)
    private OffsetDateTime verifiedAt;

    @PrePersist
    protected void onCreate() {
        if (id == null) id = UUID.randomUUID();
        if (verifiedAt == null) verifiedAt = OffsetDateTime.now();
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getRequestId() { return requestId; }
    public void setRequestId(UUID requestId) { this.requestId = requestId; }
    public String getVerifierId() { return verifierId; }
    public void setVerifierId(String verifierId) { this.verifierId = verifierId; }
    public String getVerifierRole() { return verifierRole; }
    public void setVerifierRole(String verifierRole) { this.verifierRole = verifierRole; }
    public String getVerificationOutcome() { return verificationOutcome; }
    public void setVerificationOutcome(String verificationOutcome) { this.verificationOutcome = verificationOutcome; }
    public String getSiteNotes() { return siteNotes; }
    public void setSiteNotes(String siteNotes) { this.siteNotes = siteNotes; }
    public BigDecimal getVerifiedLatitude() { return verifiedLatitude; }
    public void setVerifiedLatitude(BigDecimal verifiedLatitude) { this.verifiedLatitude = verifiedLatitude; }
    public BigDecimal getVerifiedLongitude() { return verifiedLongitude; }
    public void setVerifiedLongitude(BigDecimal verifiedLongitude) { this.verifiedLongitude = verifiedLongitude; }
    public OffsetDateTime getVerifiedAt() { return verifiedAt; }
    public void setVerifiedAt(OffsetDateTime verifiedAt) { this.verifiedAt = verifiedAt; }
}
