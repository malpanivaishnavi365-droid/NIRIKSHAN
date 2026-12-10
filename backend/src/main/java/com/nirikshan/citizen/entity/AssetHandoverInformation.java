package com.nirikshan.citizen.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "asset_handover_information")
public class AssetHandoverInformation {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "project_id", nullable = false, unique = true)
    private UUID projectId;

    @Column(name = "asset_name", length = 255)
    private String assetName;

    @Column(name = "asset_type", length = 100)
    private String assetType;

    @Column(name = "implementing_agency_name", length = 200)
    private String implementingAgencyName;

    @Column(name = "user_agency_name", length = 200)
    private String userAgencyName;

    @Column(name = "handover_date")
    private LocalDate handoverDate;

    @Column(name = "asset_register_ref", length = 120)
    private String assetRegisterRef;

    @Column(name = "maintenance_agency_name", length = 200)
    private String maintenanceAgencyName;

    @Column(name = "maintenance_contact_public", length = 255)
    private String maintenanceContactPublic;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        if (id == null) id = UUID.randomUUID();
        if (updatedAt == null) updatedAt = OffsetDateTime.now();
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getProjectId() { return projectId; }
    public void setProjectId(UUID projectId) { this.projectId = projectId; }
    public String getAssetName() { return assetName; }
    public void setAssetName(String assetName) { this.assetName = assetName; }
    public String getAssetType() { return assetType; }
    public void setAssetType(String assetType) { this.assetType = assetType; }
    public String getImplementingAgencyName() { return implementingAgencyName; }
    public void setImplementingAgencyName(String implementingAgencyName) { this.implementingAgencyName = implementingAgencyName; }
    public String getUserAgencyName() { return userAgencyName; }
    public void setUserAgencyName(String userAgencyName) { this.userAgencyName = userAgencyName; }
    public LocalDate getHandoverDate() { return handoverDate; }
    public void setHandoverDate(LocalDate handoverDate) { this.handoverDate = handoverDate; }
    public String getAssetRegisterRef() { return assetRegisterRef; }
    public void setAssetRegisterRef(String assetRegisterRef) { this.assetRegisterRef = assetRegisterRef; }
    public String getMaintenanceAgencyName() { return maintenanceAgencyName; }
    public void setMaintenanceAgencyName(String maintenanceAgencyName) { this.maintenanceAgencyName = maintenanceAgencyName; }
    public String getMaintenanceContactPublic() { return maintenanceContactPublic; }
    public void setMaintenanceContactPublic(String maintenanceContactPublic) { this.maintenanceContactPublic = maintenanceContactPublic; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
}
