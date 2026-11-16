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
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Entity representing an official Measurement Book (MB) registered for an engineering project.
 * Maps to table: measurement_books
 */
@Entity
@Table(name = "measurement_books")
public class MeasurementBook {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "evidence_record_id")
    private EvidenceRecord evidenceRecord;

    @Column(name = "mb_number", length = 64, nullable = false)
    private String mbNumber;

    @Column(name = "date_of_issue")
    private LocalDate dateOfIssue;

    @Column(name = "custodian_je_ref", length = 128)
    private String custodianJeRef;

    @Column(name = "supervising_ae_ref", length = 128)
    private String supervisingAeRef;

    @Column(name = "status", length = 32)
    private String status = "IN_USE";

    @OneToMany(mappedBy = "measurementBook", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<MbEntry> entries = new ArrayList<>();

    public MeasurementBook() {
    }

    public MeasurementBook(UUID id, Project project, String mbNumber) {
        this.id = id;
        this.project = project;
        this.mbNumber = mbNumber;
        this.status = "IN_USE";
    }

    @PrePersist
    public void prePersist() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
        if (this.status == null) {
            this.status = "IN_USE";
        }
    }

    public void addEntry(MbEntry entry) {
        entries.add(entry);
        entry.setMeasurementBook(this);
    }

    public void removeEntry(MbEntry entry) {
        entries.remove(entry);
        entry.setMeasurementBook(null);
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

    public EvidenceRecord getEvidenceRecord() {
        return evidenceRecord;
    }

    public void setEvidenceRecord(EvidenceRecord evidenceRecord) {
        this.evidenceRecord = evidenceRecord;
    }

    public String getMbNumber() {
        return mbNumber;
    }

    public void setMbNumber(String mbNumber) {
        this.mbNumber = mbNumber;
    }

    public LocalDate getDateOfIssue() {
        return dateOfIssue;
    }

    public void setDateOfIssue(LocalDate dateOfIssue) {
        this.dateOfIssue = dateOfIssue;
    }

    public String getCustodianJeRef() {
        return custodianJeRef;
    }

    public void setCustodianJeRef(String custodianJeRef) {
        this.custodianJeRef = custodianJeRef;
    }

    public String getSupervisingAeRef() {
        return supervisingAeRef;
    }

    public void setSupervisingAeRef(String supervisingAeRef) {
        this.supervisingAeRef = supervisingAeRef;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public List<MbEntry> getEntries() {
        return entries;
    }

    public void setEntries(List<MbEntry> entries) {
        this.entries = entries;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        MeasurementBook that = (MeasurementBook) o;
        return id != null && Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "MeasurementBook{" +
                "id=" + id +
                ", mbNumber='" + mbNumber + '\'' +
                ", dateOfIssue=" + dateOfIssue +
                ", custodianJeRef='" + custodianJeRef + '\'' +
                ", supervisingAeRef='" + supervisingAeRef + '\'' +
                ", status='" + status + '\'' +
                '}';
    }
}
