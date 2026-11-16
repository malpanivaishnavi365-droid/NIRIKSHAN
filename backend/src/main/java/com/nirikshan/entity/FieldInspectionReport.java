package com.nirikshan.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Entity representing an independent official field inspection report logged by a designated officer.
 * Linked directly to Project (1:N) without requiring an AI assessment to exist.
 * Maps to table: field_inspection_reports
 */
@Entity
@Table(name = "field_inspection_reports")
public class FieldInspectionReport {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @Column(name = "inspecting_officer_ref", length = 128, nullable = false)
    private String inspectingOfficerRef;

    @Column(name = "officer_designation", length = 64, nullable = false)
    private String officerDesignation;

    @Column(name = "inspection_date", nullable = false)
    private LocalDate inspectionDate;

    @Column(name = "observed_physical_stage", length = 32, nullable = false)
    private String observedPhysicalStage;

    @Column(name = "measurement_verification_status", length = 32, nullable = false)
    private String measurementVerificationStatus;

    @Column(name = "inspection_remarks", columnDefinition = "TEXT", nullable = false)
    private String inspectionRemarks;

    @Column(name = "disposition", length = 32, nullable = false)
    private String disposition;

    @Column(name = "created_at")
    private OffsetDateTime createdAt;

    public FieldInspectionReport() {
    }

    public FieldInspectionReport(UUID id, Project project, String inspectingOfficerRef,
                                 String officerDesignation, LocalDate inspectionDate,
                                 String observedPhysicalStage, String measurementVerificationStatus,
                                 String inspectionRemarks, String disposition) {
        this.id = id;
        this.project = project;
        this.inspectingOfficerRef = inspectingOfficerRef;
        this.officerDesignation = officerDesignation;
        this.inspectionDate = inspectionDate;
        this.observedPhysicalStage = observedPhysicalStage;
        this.measurementVerificationStatus = measurementVerificationStatus;
        this.inspectionRemarks = inspectionRemarks;
        this.disposition = disposition;
        this.createdAt = OffsetDateTime.now();
    }

    @PrePersist
    public void prePersist() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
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

    public Project getProject() {
        return project;
    }

    public void setProject(Project project) {
        this.project = project;
    }

    public String getInspectingOfficerRef() {
        return inspectingOfficerRef;
    }

    public void setInspectingOfficerRef(String inspectingOfficerRef) {
        this.inspectingOfficerRef = inspectingOfficerRef;
    }

    public String getOfficerDesignation() {
        return officerDesignation;
    }

    public void setOfficerDesignation(String officerDesignation) {
        this.officerDesignation = officerDesignation;
    }

    public LocalDate getInspectionDate() {
        return inspectionDate;
    }

    public void setInspectionDate(LocalDate inspectionDate) {
        this.inspectionDate = inspectionDate;
    }

    public String getObservedPhysicalStage() {
        return observedPhysicalStage;
    }

    public void setObservedPhysicalStage(String observedPhysicalStage) {
        this.observedPhysicalStage = observedPhysicalStage;
    }

    public String getMeasurementVerificationStatus() {
        return measurementVerificationStatus;
    }

    public void setMeasurementVerificationStatus(String measurementVerificationStatus) {
        this.measurementVerificationStatus = measurementVerificationStatus;
    }

    public String getInspectionRemarks() {
        return inspectionRemarks;
    }

    public void setInspectionRemarks(String inspectionRemarks) {
        this.inspectionRemarks = inspectionRemarks;
    }

    public String getDisposition() {
        return disposition;
    }

    public void setDisposition(String disposition) {
        this.disposition = disposition;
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
        FieldInspectionReport that = (FieldInspectionReport) o;
        return id != null && Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "FieldInspectionReport{" +
                "id=" + id +
                ", inspectingOfficerRef='" + inspectingOfficerRef + '\'' +
                ", officerDesignation='" + officerDesignation + '\'' +
                ", inspectionDate=" + inspectionDate +
                ", observedPhysicalStage='" + observedPhysicalStage + '\'' +
                ", measurementVerificationStatus='" + measurementVerificationStatus + '\'' +
                ", disposition='" + disposition + '\'' +
                '}';
    }
}
