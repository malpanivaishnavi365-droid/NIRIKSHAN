package com.nirikshan.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import org.locationtech.jts.geom.Point;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Entity representing an MPLADS Project Master record (Aggregate Root).
 * Maps to table: projects
 */
@Entity
@Table(name = "projects")
public class Project {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "source_record_ref")
    private ImportedSourceRecord sourceRecordRef;

    @Column(name = "work_code", length = 64, unique = true, nullable = false)
    private String workCode;

    @Column(name = "title", columnDefinition = "TEXT", nullable = false)
    private String title;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "work_category", length = 64, nullable = false)
    private String workCategory;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "constituency_id", nullable = false)
    private Constituency constituency;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "mp_id", nullable = false)
    private MP mp;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "district_authority_id")
    private DistrictAuthority districtAuthority;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "implementing_agency_id")
    private ImplementingAgency implementingAgency;

    @Column(name = "location_geom", columnDefinition = "geometry(Point, 4326)", nullable = false)
    private Point locationGeom;

    @Column(name = "location_precision", length = 32)
    private String locationPrecision = "APPROXIMATE_VILLAGE_CENTROID";

    @Column(name = "village_town", length = 128)
    private String villageTown;

    @Column(name = "block_tehsil", length = 128)
    private String blockTehsil;

    @Column(name = "district", length = 64, nullable = false)
    private String district;

    @Column(name = "state", length = 64, nullable = false)
    private String state;

    @Column(name = "estimated_cost", precision = 14, scale = 2, nullable = false)
    private BigDecimal estimatedCost;

    @Column(name = "sanctioned_amount", precision = 14, scale = 2, nullable = false)
    private BigDecimal sanctionedAmount;

    @Column(name = "cumulative_expenditure", precision = 14, scale = 2)
    private BigDecimal cumulativeExpenditure = BigDecimal.ZERO;

    @Column(name = "recommended_date", nullable = false)
    private LocalDate recommendedDate;

    @Column(name = "sanction_date")
    private LocalDate sanctionDate;

    @Column(name = "work_order_date")
    private LocalDate workOrderDate;

    @Column(name = "stipulated_completion_date")
    private LocalDate stipulatedCompletionDate;

    @Column(name = "actual_completion_date")
    private LocalDate actualCompletionDate;

    @Column(name = "reported_physical_progress_pct", precision = 5, scale = 2)
    private BigDecimal reportedPhysicalProgressPct = BigDecimal.ZERO;

    @Column(name = "status", length = 32, nullable = false)
    private String status = "RECOMMENDED";

    @Column(name = "created_at")
    private OffsetDateTime createdAt;

    @Column(name = "updated_at")
    private OffsetDateTime updatedAt;

    @OneToMany(mappedBy = "project", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<Recommendation> recommendations = new ArrayList<>();

    @OneToMany(mappedBy = "project", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<SanctionOrder> sanctionOrders = new ArrayList<>();

    public Project() {
    }

    public Project(UUID id, String workCode, String title, String workCategory, Constituency constituency, MP mp,
                   Point locationGeom, String district, String state, BigDecimal estimatedCost, BigDecimal sanctionedAmount,
                   LocalDate recommendedDate) {
        this.id = id;
        this.workCode = workCode;
        this.title = title;
        this.workCategory = workCategory;
        this.constituency = constituency;
        this.mp = mp;
        this.locationGeom = locationGeom;
        this.district = district;
        this.state = state;
        this.estimatedCost = estimatedCost;
        this.sanctionedAmount = sanctionedAmount;
        this.recommendedDate = recommendedDate;
        this.createdAt = OffsetDateTime.now();
        this.updatedAt = OffsetDateTime.now();
    }

    @PrePersist
    public void prePersist() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
        if (this.createdAt == null) {
            this.createdAt = OffsetDateTime.now();
        }
        if (this.updatedAt == null) {
            this.updatedAt = OffsetDateTime.now();
        }
        if (this.locationPrecision == null) {
            this.locationPrecision = "APPROXIMATE_VILLAGE_CENTROID";
        }
        if (this.cumulativeExpenditure == null) {
            this.cumulativeExpenditure = BigDecimal.ZERO;
        }
        if (this.reportedPhysicalProgressPct == null) {
            this.reportedPhysicalProgressPct = BigDecimal.ZERO;
        }
        if (this.status == null) {
            this.status = "RECOMMENDED";
        }
        if (this.locationGeom != null && this.locationGeom.getSRID() == 0) {
            this.locationGeom.setSRID(4326);
        }
    }

    @PreUpdate
    public void preUpdate() {
        this.updatedAt = OffsetDateTime.now();
    }

    public void addRecommendation(Recommendation recommendation) {
        recommendations.add(recommendation);
        recommendation.setProject(this);
    }

    public void removeRecommendation(Recommendation recommendation) {
        recommendations.remove(recommendation);
        recommendation.setProject(null);
    }

    public void addSanctionOrder(SanctionOrder sanctionOrder) {
        sanctionOrders.add(sanctionOrder);
        sanctionOrder.setProject(this);
    }

    public void removeSanctionOrder(SanctionOrder sanctionOrder) {
        sanctionOrders.remove(sanctionOrder);
        sanctionOrder.setProject(null);
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public ImportedSourceRecord getSourceRecordRef() {
        return sourceRecordRef;
    }

    public void setSourceRecordRef(ImportedSourceRecord sourceRecordRef) {
        this.sourceRecordRef = sourceRecordRef;
    }

    public String getWorkCode() {
        return workCode;
    }

    public void setWorkCode(String workCode) {
        this.workCode = workCode;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getWorkCategory() {
        return workCategory;
    }

    public void setWorkCategory(String workCategory) {
        this.workCategory = workCategory;
    }

    public Constituency getConstituency() {
        return constituency;
    }

    public void setConstituency(Constituency constituency) {
        this.constituency = constituency;
    }

    public MP getMp() {
        return mp;
    }

    public void setMp(MP mp) {
        this.mp = mp;
    }

    public DistrictAuthority getDistrictAuthority() {
        return districtAuthority;
    }

    public void setDistrictAuthority(DistrictAuthority districtAuthority) {
        this.districtAuthority = districtAuthority;
    }

    public ImplementingAgency getImplementingAgency() {
        return implementingAgency;
    }

    public void setImplementingAgency(ImplementingAgency implementingAgency) {
        this.implementingAgency = implementingAgency;
    }

    public Point getLocationGeom() {
        return locationGeom;
    }

    public void setLocationGeom(Point locationGeom) {
        this.locationGeom = locationGeom;
        if (this.locationGeom != null && this.locationGeom.getSRID() == 0) {
            this.locationGeom.setSRID(4326);
        }
    }

    public String getLocationPrecision() {
        return locationPrecision;
    }

    public void setLocationPrecision(String locationPrecision) {
        this.locationPrecision = locationPrecision;
    }

    public String getVillageTown() {
        return villageTown;
    }

    public void setVillageTown(String villageTown) {
        this.villageTown = villageTown;
    }

    public String getBlockTehsil() {
        return blockTehsil;
    }

    public void setBlockTehsil(String blockTehsil) {
        this.blockTehsil = blockTehsil;
    }

    public String getDistrict() {
        return district;
    }

    public void setDistrict(String district) {
        this.district = district;
    }

    public String getState() {
        return state;
    }

    public void setState(String state) {
        this.state = state;
    }

    public BigDecimal getEstimatedCost() {
        return estimatedCost;
    }

    public void setEstimatedCost(BigDecimal estimatedCost) {
        this.estimatedCost = estimatedCost;
    }

    public BigDecimal getSanctionedAmount() {
        return sanctionedAmount;
    }

    public void setSanctionedAmount(BigDecimal sanctionedAmount) {
        this.sanctionedAmount = sanctionedAmount;
    }

    public BigDecimal getCumulativeExpenditure() {
        return cumulativeExpenditure;
    }

    public void setCumulativeExpenditure(BigDecimal cumulativeExpenditure) {
        this.cumulativeExpenditure = cumulativeExpenditure;
    }

    public LocalDate getRecommendedDate() {
        return recommendedDate;
    }

    public void setRecommendedDate(LocalDate recommendedDate) {
        this.recommendedDate = recommendedDate;
    }

    public LocalDate getSanctionDate() {
        return sanctionDate;
    }

    public void setSanctionDate(LocalDate sanctionDate) {
        this.sanctionDate = sanctionDate;
    }

    public LocalDate getWorkOrderDate() {
        return workOrderDate;
    }

    public void setWorkOrderDate(LocalDate workOrderDate) {
        this.workOrderDate = workOrderDate;
    }

    public LocalDate getStipulatedCompletionDate() {
        return stipulatedCompletionDate;
    }

    public void setStipulatedCompletionDate(LocalDate stipulatedCompletionDate) {
        this.stipulatedCompletionDate = stipulatedCompletionDate;
    }

    public LocalDate getActualCompletionDate() {
        return actualCompletionDate;
    }

    public void setActualCompletionDate(LocalDate actualCompletionDate) {
        this.actualCompletionDate = actualCompletionDate;
    }

    public BigDecimal getReportedPhysicalProgressPct() {
        return reportedPhysicalProgressPct;
    }

    public void setReportedPhysicalProgressPct(BigDecimal reportedPhysicalProgressPct) {
        this.reportedPhysicalProgressPct = reportedPhysicalProgressPct;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(OffsetDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(OffsetDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    public List<Recommendation> getRecommendations() {
        return recommendations;
    }

    public void setRecommendations(List<Recommendation> recommendations) {
        this.recommendations = recommendations;
    }

    public List<SanctionOrder> getSanctionOrders() {
        return sanctionOrders;
    }

    public void setSanctionOrders(List<SanctionOrder> sanctionOrders) {
        this.sanctionOrders = sanctionOrders;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Project project = (Project) o;
        return id != null && Objects.equals(id, project.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "Project{" +
                "id=" + id +
                ", workCode='" + workCode + '\'' +
                ", title='" + title + '\'' +
                ", workCategory='" + workCategory + '\'' +
                ", status='" + status + '\'' +
                ", district='" + district + '\'' +
                ", state='" + state + '\'' +
                ", estimatedCost=" + estimatedCost +
                ", sanctionedAmount=" + sanctionedAmount +
                '}';
    }
}
