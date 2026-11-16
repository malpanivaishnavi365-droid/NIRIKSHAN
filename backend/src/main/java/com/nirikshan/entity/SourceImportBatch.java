package com.nirikshan.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Entity representing an ingestion batch from eSAKSHI or another upstream provenance source.
 * Maps to table: source_import_batches
 */
@Entity
@Table(name = "source_import_batches")
public class SourceImportBatch {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "source_system", length = 64, nullable = false)
    private String sourceSystem = "eSAKSHI_EXPORT";

    @Column(name = "batch_reference", length = 128, nullable = false)
    private String batchReference;

    @Column(name = "import_type", length = 32, nullable = false)
    private String importType;

    @Column(name = "imported_by", length = 128, nullable = false)
    private String importedBy;

    @Column(name = "started_at")
    private OffsetDateTime startedAt;

    @Column(name = "completed_at")
    private OffsetDateTime completedAt;

    @Column(name = "status", length = 32, nullable = false)
    private String status = "IN_PROGRESS";

    @Column(name = "records_count")
    private Integer recordsCount = 0;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "metadata", columnDefinition = "jsonb")
    private String metadata;

    @OneToMany(mappedBy = "importBatch", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<ImportedSourceRecord> records = new ArrayList<>();

    public SourceImportBatch() {
    }

    public SourceImportBatch(UUID id, String sourceSystem, String batchReference, String importType, String importedBy) {
        this.id = id;
        this.sourceSystem = sourceSystem != null ? sourceSystem : "eSAKSHI_EXPORT";
        this.batchReference = batchReference;
        this.importType = importType;
        this.importedBy = importedBy;
        this.startedAt = OffsetDateTime.now();
        this.status = "IN_PROGRESS";
        this.recordsCount = 0;
    }

    @PrePersist
    public void prePersist() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
        if (this.startedAt == null) {
            this.startedAt = OffsetDateTime.now();
        }
        if (this.sourceSystem == null) {
            this.sourceSystem = "eSAKSHI_EXPORT";
        }
        if (this.status == null) {
            this.status = "IN_PROGRESS";
        }
        if (this.recordsCount == null) {
            this.recordsCount = 0;
        }
    }

    public void addRecord(ImportedSourceRecord record) {
        records.add(record);
        record.setImportBatch(this);
    }

    public void removeRecord(ImportedSourceRecord record) {
        records.remove(record);
        record.setImportBatch(null);
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getSourceSystem() {
        return sourceSystem;
    }

    public void setSourceSystem(String sourceSystem) {
        this.sourceSystem = sourceSystem;
    }

    public String getBatchReference() {
        return batchReference;
    }

    public void setBatchReference(String batchReference) {
        this.batchReference = batchReference;
    }

    public String getImportType() {
        return importType;
    }

    public void setImportType(String importType) {
        this.importType = importType;
    }

    public String getImportedBy() {
        return importedBy;
    }

    public void setImportedBy(String importedBy) {
        this.importedBy = importedBy;
    }

    public OffsetDateTime getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(OffsetDateTime startedAt) {
        this.startedAt = startedAt;
    }

    public OffsetDateTime getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(OffsetDateTime completedAt) {
        this.completedAt = completedAt;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Integer getRecordsCount() {
        return recordsCount;
    }

    public void setRecordsCount(Integer recordsCount) {
        this.recordsCount = recordsCount;
    }

    public String getMetadata() {
        return metadata;
    }

    public void setMetadata(String metadata) {
        this.metadata = metadata;
    }

    public List<ImportedSourceRecord> getRecords() {
        return records;
    }

    public void setRecords(List<ImportedSourceRecord> records) {
        this.records = records;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        SourceImportBatch that = (SourceImportBatch) o;
        return id != null && Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "SourceImportBatch{" +
                "id=" + id +
                ", sourceSystem='" + sourceSystem + '\'' +
                ", batchReference='" + batchReference + '\'' +
                ", importType='" + importType + '\'' +
                ", status='" + status + '\'' +
                ", recordsCount=" + recordsCount +
                '}';
    }
}
