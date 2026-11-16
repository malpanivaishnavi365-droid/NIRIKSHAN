package com.nirikshan.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Entity representing an official contractor/vendor master record.
 * Maps to table: contractor_records
 */
@Entity
@Table(name = "contractor_records")
public class ContractorRecord {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "reported_name", length = 128, nullable = false)
    private String reportedName;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reporting_agency_id")
    private ImplementingAgency reportingAgency;

    @Column(name = "registration_grade", length = 32)
    private String registrationGrade;

    @Column(name = "created_at")
    private OffsetDateTime createdAt;

    public ContractorRecord() {
    }

    public ContractorRecord(UUID id, String reportedName, ImplementingAgency reportingAgency, String registrationGrade) {
        this.id = id;
        this.reportedName = reportedName;
        this.reportingAgency = reportingAgency;
        this.registrationGrade = registrationGrade;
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

    public String getReportedName() {
        return reportedName;
    }

    public void setReportedName(String reportedName) {
        this.reportedName = reportedName;
    }

    public ImplementingAgency getReportingAgency() {
        return reportingAgency;
    }

    public void setReportingAgency(ImplementingAgency reportingAgency) {
        this.reportingAgency = reportingAgency;
    }

    public String getRegistrationGrade() {
        return registrationGrade;
    }

    public void setRegistrationGrade(String registrationGrade) {
        this.registrationGrade = registrationGrade;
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
        ContractorRecord that = (ContractorRecord) o;
        return id != null && Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "ContractorRecord{" +
                "id=" + id +
                ", reportedName='" + reportedName + '\'' +
                ", registrationGrade='" + registrationGrade + '\'' +
                ", createdAt=" + createdAt +
                '}';
    }
}
