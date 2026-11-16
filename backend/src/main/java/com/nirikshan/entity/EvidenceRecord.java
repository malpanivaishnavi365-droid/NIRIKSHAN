package com.nirikshan.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Entity representing an immutable primary evidence asset in the Evidence Vault.
 * Maps to table: evidence_records
 */
@Entity
@Table(name = "evidence_records")
public class EvidenceRecord {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @Column(name = "evidence_type", length = 64, nullable = false)
    private String evidenceType;

    @Column(name = "source_type", length = 64, nullable = false)
    private String sourceType;

    @Column(name = "source_reference_id", length = 128)
    private String sourceReferenceId;

    @Column(name = "record_date")
    private LocalDate recordDate;

    @Column(name = "ingestion_timestamp")
    private OffsetDateTime ingestionTimestamp;

    @Column(name = "recorder_actor_ref", length = 128)
    private String recorderActorRef;

    @Column(name = "document_reference_uri", columnDefinition = "TEXT", nullable = false)
    private String documentReferenceUri;

    @Column(name = "sha256_hash", length = 64)
    private String sha256Hash;

    @Column(name = "file_mime_type", length = 64)
    private String fileMimeType;

    @Column(name = "file_size_bytes")
    private Long fileSizeBytes;

    @Column(name = "verification_status", length = 32, nullable = false)
    private String verificationStatus = "UNVERIFIED";

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "metadata", columnDefinition = "jsonb")
    private String metadata;

    public EvidenceRecord() {
    }

    public EvidenceRecord(UUID id, Project project, String evidenceType, String sourceType, String documentReferenceUri) {
        this.id = id;
        this.project = project;
        this.evidenceType = evidenceType;
        this.sourceType = sourceType;
        this.documentReferenceUri = documentReferenceUri;
        this.verificationStatus = "UNVERIFIED";
        this.ingestionTimestamp = OffsetDateTime.now();
    }

    @PrePersist
    public void prePersist() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
        if (this.verificationStatus == null) {
            this.verificationStatus = "UNVERIFIED";
        }
        if (this.ingestionTimestamp == null) {
            this.ingestionTimestamp = OffsetDateTime.now();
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

    public String getEvidenceType() {
        return evidenceType;
    }

    public void setEvidenceType(String evidenceType) {
        this.evidenceType = evidenceType;
    }

    public String getSourceType() {
        return sourceType;
    }

    public void setSourceType(String sourceType) {
        this.sourceType = sourceType;
    }

    public String getSourceReferenceId() {
        return sourceReferenceId;
    }

    public void setSourceReferenceId(String sourceReferenceId) {
        this.sourceReferenceId = sourceReferenceId;
    }

    public LocalDate getRecordDate() {
        return recordDate;
    }

    public void setRecordDate(LocalDate recordDate) {
        this.recordDate = recordDate;
    }

    public OffsetDateTime getIngestionTimestamp() {
        return ingestionTimestamp;
    }

    public void setIngestionTimestamp(OffsetDateTime ingestionTimestamp) {
        this.ingestionTimestamp = ingestionTimestamp;
    }

    public String getRecorderActorRef() {
        return recorderActorRef;
    }

    public void setRecorderActorRef(String recorderActorRef) {
        this.recorderActorRef = recorderActorRef;
    }

    public String getDocumentReferenceUri() {
        return documentReferenceUri;
    }

    public void setDocumentReferenceUri(String documentReferenceUri) {
        this.documentReferenceUri = documentReferenceUri;
    }

    public String getSha256Hash() {
        return sha256Hash;
    }

    public void setSha256Hash(String sha256Hash) {
        this.sha256Hash = sha256Hash;
    }

    public String getFileMimeType() {
        return fileMimeType;
    }

    public void setFileMimeType(String fileMimeType) {
        this.fileMimeType = fileMimeType;
    }

    public Long getFileSizeBytes() {
        return fileSizeBytes;
    }

    public void setFileSizeBytes(Long fileSizeBytes) {
        this.fileSizeBytes = fileSizeBytes;
    }

    public String getVerificationStatus() {
        return verificationStatus;
    }

    public void setVerificationStatus(String verificationStatus) {
        this.verificationStatus = verificationStatus;
    }

    public String getMetadata() {
        return metadata;
    }

    public void setMetadata(String metadata) {
        this.metadata = metadata;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        EvidenceRecord that = (EvidenceRecord) o;
        return id != null && Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "EvidenceRecord{" +
                "id=" + id +
                ", evidenceType='" + evidenceType + '\'' +
                ", sourceType='" + sourceType + '\'' +
                ", verificationStatus='" + verificationStatus + '\'' +
                ", sha256Hash='" + sha256Hash + '\'' +
                '}';
    }
}
