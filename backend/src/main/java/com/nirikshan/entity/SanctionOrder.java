package com.nirikshan.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/**
 * Entity representing an Administrative & Financial Sanction Order issued by the District Authority.
 * Maps to table: sanction_orders
 */
@Entity
@Table(name = "sanction_orders")
public class SanctionOrder {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "source_record_ref")
    private ImportedSourceRecord sourceRecordRef;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "district_authority_id", nullable = false)
    private DistrictAuthority districtAuthority;

    @Column(name = "as_number", length = 128, nullable = false)
    private String asNumber;

    @Column(name = "as_date", nullable = false)
    private LocalDate asDate;

    @Column(name = "fs_number", length = 128, nullable = false)
    private String fsNumber;

    @Column(name = "fs_date", nullable = false)
    private LocalDate fsDate;

    @Column(name = "sanctioned_amount", precision = 14, scale = 2, nullable = false)
    private BigDecimal sanctionedAmount;

    @Column(name = "stipulated_months", nullable = false)
    private Integer stipulatedMonths;

    public SanctionOrder() {
    }

    public SanctionOrder(UUID id, Project project, DistrictAuthority districtAuthority, String asNumber, LocalDate asDate,
                         String fsNumber, LocalDate fsDate, BigDecimal sanctionedAmount, Integer stipulatedMonths) {
        this.id = id;
        this.project = project;
        this.districtAuthority = districtAuthority;
        this.asNumber = asNumber;
        this.asDate = asDate;
        this.fsNumber = fsNumber;
        this.fsDate = fsDate;
        this.sanctionedAmount = sanctionedAmount;
        this.stipulatedMonths = stipulatedMonths;
    }

    @PrePersist
    public void prePersist() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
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

    public Project getProject() {
        return project;
    }

    public void setProject(Project project) {
        this.project = project;
    }

    public DistrictAuthority getDistrictAuthority() {
        return districtAuthority;
    }

    public void setDistrictAuthority(DistrictAuthority districtAuthority) {
        this.districtAuthority = districtAuthority;
    }

    public String getAsNumber() {
        return asNumber;
    }

    public void setAsNumber(String asNumber) {
        this.asNumber = asNumber;
    }

    public LocalDate getAsDate() {
        return asDate;
    }

    public void setAsDate(LocalDate asDate) {
        this.asDate = asDate;
    }

    public String getFsNumber() {
        return fsNumber;
    }

    public void setFsNumber(String fsNumber) {
        this.fsNumber = fsNumber;
    }

    public LocalDate getFsDate() {
        return fsDate;
    }

    public void setFsDate(LocalDate fsDate) {
        this.fsDate = fsDate;
    }

    public BigDecimal getSanctionedAmount() {
        return sanctionedAmount;
    }

    public void setSanctionedAmount(BigDecimal sanctionedAmount) {
        this.sanctionedAmount = sanctionedAmount;
    }

    public Integer getStipulatedMonths() {
        return stipulatedMonths;
    }

    public void setStipulatedMonths(Integer stipulatedMonths) {
        this.stipulatedMonths = stipulatedMonths;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        SanctionOrder that = (SanctionOrder) o;
        return id != null && Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "SanctionOrder{" +
                "id=" + id +
                ", asNumber='" + asNumber + '\'' +
                ", asDate=" + asDate +
                ", fsNumber='" + fsNumber + '\'' +
                ", fsDate=" + fsDate +
                ", sanctionedAmount=" + sanctionedAmount +
                ", stipulatedMonths=" + stipulatedMonths +
                '}';
    }
}
