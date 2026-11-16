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

import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Entity representing an individual raw source record within an import batch.
 * Maps to table: imported_source_records
 */
@Entity
@Table(name = "imported_source_records")
public class ImportedSourceRecord {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "import_batch_id", nullable = false)
    private SourceImportBatch importBatch;

    @Column(name = "source_entity_type", length = 64, nullable = false)
    private String sourceEntityType;

    @Column(name = "source_record_id", length = 128, nullable = false)
    private String sourceRecordId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "raw_payload", columnDefinition = "jsonb", nullable = false)
    private String rawPayload;

    @Column(name = "ingestion_timestamp")
    private OffsetDateTime ingestionTimestamp;

    public ImportedSourceRecord() {
    }

    public ImportedSourceRecord(UUID id, SourceImportBatch importBatch, String sourceEntityType, String sourceRecordId, String rawPayload) {
        this.id = id;
        this.importBatch = importBatch;
        this.sourceEntityType = sourceEntityType;
        this.sourceRecordId = sourceRecordId;
        this.rawPayload = rawPayload;
        this.ingestionTimestamp = OffsetDateTime.now();
    }

    @PrePersist
    public void prePersist() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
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

    public SourceImportBatch getImportBatch() {
        return importBatch;
    }

    public void setImportBatch(SourceImportBatch importBatch) {
        this.importBatch = importBatch;
    }

    public String getSourceEntityType() {
        return sourceEntityType;
    }

    public void setSourceEntityType(String sourceEntityType) {
        this.sourceEntityType = sourceEntityType;
    }

    public String getSourceRecordId() {
        return sourceRecordId;
    }

    public void setSourceRecordId(String sourceRecordId) {
        this.sourceRecordId = sourceRecordId;
    }

    public String getRawPayload() {
        return rawPayload;
    }

    public void setRawPayload(String rawPayload) {
        this.rawPayload = rawPayload;
    }

    public OffsetDateTime getIngestionTimestamp() {
        return ingestionTimestamp;
    }

    public void setIngestionTimestamp(OffsetDateTime ingestionTimestamp) {
        this.ingestionTimestamp = ingestionTimestamp;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ImportedSourceRecord that = (ImportedSourceRecord) o;
        return id != null && Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "ImportedSourceRecord{" +
                "id=" + id +
                ", sourceEntityType='" + sourceEntityType + '\'' +
                ", sourceRecordId='" + sourceRecordId + '\'' +
                ", ingestionTimestamp=" + ingestionTimestamp +
                '}';
    }
}
