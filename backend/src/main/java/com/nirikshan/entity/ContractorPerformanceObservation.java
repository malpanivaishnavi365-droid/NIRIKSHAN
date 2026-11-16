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
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Entity representing an official contractor performance observation or compliance notice.
 * Maps to table: contractor_performance_observations
 */
@Entity
@Table(name = "contractor_performance_observations")
public class ContractorPerformanceObservation {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "contractor_id", nullable = false)
    private ContractorRecord contractor;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "project_id")
    private Project project;

    @Column(name = "observation_type", length = 64, nullable = false)
    private String observationType;

    @Column(name = "details", columnDefinition = "TEXT", nullable = false)
    private String details;

    @Column(name = "reported_delay_days", precision = 6, scale = 2)
    private BigDecimal reportedDelayDays = BigDecimal.ZERO;

    @Column(name = "recorded_date", nullable = false)
    private LocalDate recordedDate;

    @Column(name = "reporting_officer_ref", length = 128)
    private String reportingOfficerRef;

    @Column(name = "created_at")
    private OffsetDateTime createdAt;

    public ContractorPerformanceObservation() {
    }

    public ContractorPerformanceObservation(UUID id, ContractorRecord contractor, Project project,
                                            String observationType, String details, LocalDate recordedDate) {
        this.id = id;
        this.contractor = contractor;
        this.project = project;
        this.observationType = observationType;
        this.details = details;
        this.recordedDate = recordedDate;
        this.reportedDelayDays = BigDecimal.ZERO;
        this.createdAt = OffsetDateTime.now();
    }

    @PrePersist
    public void prePersist() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
        if (this.reportedDelayDays == null) {
            this.reportedDelayDays = BigDecimal.ZERO;
        }
        if (this.createdAt == null) {
            this.createdAt = OffsetDateTime.now();
        }
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public ContractorRecord getContractor() {
        return contractor;
    }

    public void setContractor(ContractorRecord contractor) {
        this.contractor = contractor;
    }

    public Project getProject() {
        return project;
    }

    public void setProject(Project project) {
        this.project = project;
    }

    public String getObservationType() {
        return observationType;
    }

    public void setObservationType(String observationType) {
        this.observationType = observationType;
    }

    public String getDetails() {
        return details;
    }

    public void setDetails(String details) {
        this.details = details;
    }

    public BigDecimal getReportedDelayDays() {
        return reportedDelayDays;
    }

    public void setReportedDelayDays(BigDecimal reportedDelayDays) {
        this.reportedDelayDays = reportedDelayDays;
    }

    public LocalDate getRecordedDate() {
        return recordedDate;
    }

    public void setRecordedDate(LocalDate recordedDate) {
        this.recordedDate = recordedDate;
    }

    public String getReportingOfficerRef() {
        return reportingOfficerRef;
    }

    public void setReportingOfficerRef(String reportingOfficerRef) {
        this.reportingOfficerRef = reportingOfficerRef;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(OffsetDateTime createdAt) {
        this.createdAt = createdAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ContractorPerformanceObservation that = (ContractorPerformanceObservation) o;
        return id != null && Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "ContractorPerformanceObservation{" +
                "id=" + id +
                ", observationType='" + observationType + '\'' +
                ", reportedDelayDays=" + reportedDelayDays +
                ", recordedDate=" + recordedDate +
                ", reportingOfficerRef='" + reportingOfficerRef + '\'' +
                '}';
    }
}
