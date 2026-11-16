package com.nirikshan.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Entity representing an individual site photograph submitted as physical verification evidence.
 * Supports decoupled dual-track evaluation: Track A (Metadata/EXIF/pHash consistency)
 * and Track B (Computer Vision stage classification).
 * Maps to table: project_photos
 */
@Entity
@Table(name = "project_photos")
public class ProjectPhoto {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "evidence_record_id", unique = true, nullable = false)
    private EvidenceRecord evidenceRecord;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "bill_id")
    private MilestoneBill bill;

    @Column(name = "claimed_construction_stage", length = 32, nullable = false)
    private String claimedConstructionStage;

    @Column(name = "exif_latitude")
    private Double exifLatitude;

    @Column(name = "exif_longitude")
    private Double exifLongitude;

    @Column(name = "exif_capture_timestamp")
    private OffsetDateTime exifCaptureTimestamp;

    @Column(name = "camera_model_sanitized", length = 64)
    private String cameraModelSanitized;

    @Column(name = "perceptual_hash", length = 64)
    private String perceptualHash;

    @Column(name = "geodetic_distance_meters")
    private Double geodeticDistanceMeters;

    @Column(name = "is_recycled_hash")
    private Boolean isRecycledHash = false;

    @Column(name = "is_timestamp_contradictory")
    private Boolean isTimestampContradictory = false;

    @Column(name = "metadata_consistency_score", precision = 5, scale = 2)
    private BigDecimal metadataConsistencyScore = BigDecimal.ZERO;

    @Column(name = "cv_predicted_stage", length = 32)
    private String cvPredictedStage;

    @Column(name = "cv_confidence", precision = 4, scale = 3)
    private BigDecimal cvConfidence;

    @Column(name = "is_stage_mismatch")
    private Boolean isStageMismatch = false;

    @Column(name = "stage_classification_score", precision = 5, scale = 2)
    private BigDecimal stageClassificationScore = BigDecimal.ZERO;

    @Column(name = "created_at")
    private OffsetDateTime createdAt;

    public ProjectPhoto() {
    }

    public ProjectPhoto(UUID id, EvidenceRecord evidenceRecord, Project project, String claimedConstructionStage) {
        this.id = id;
        this.evidenceRecord = evidenceRecord;
        this.project = project;
        this.claimedConstructionStage = claimedConstructionStage;
        this.isRecycledHash = false;
        this.isTimestampContradictory = false;
        this.isStageMismatch = false;
        this.metadataConsistencyScore = BigDecimal.ZERO;
        this.stageClassificationScore = BigDecimal.ZERO;
        this.createdAt = OffsetDateTime.now();
    }

    @PrePersist
    public void prePersist() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
        if (this.isRecycledHash == null) {
            this.isRecycledHash = false;
        }
        if (this.isTimestampContradictory == null) {
            this.isTimestampContradictory = false;
        }
        if (this.isStageMismatch == null) {
            this.isStageMismatch = false;
        }
        if (this.metadataConsistencyScore == null) {
            this.metadataConsistencyScore = BigDecimal.ZERO;
        }
        if (this.stageClassificationScore == null) {
            this.stageClassificationScore = BigDecimal.ZERO;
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

    public EvidenceRecord getEvidenceRecord() {
        return evidenceRecord;
    }

    public void setEvidenceRecord(EvidenceRecord evidenceRecord) {
        this.evidenceRecord = evidenceRecord;
    }

    public Project getProject() {
        return project;
    }

    public void setProject(Project project) {
        this.project = project;
    }

    public MilestoneBill getBill() {
        return bill;
    }

    public void setBill(MilestoneBill bill) {
        this.bill = bill;
    }

    public String getClaimedConstructionStage() {
        return claimedConstructionStage;
    }

    public void setClaimedConstructionStage(String claimedConstructionStage) {
        this.claimedConstructionStage = claimedConstructionStage;
    }

    public Double getExifLatitude() {
        return exifLatitude;
    }

    public void setExifLatitude(Double exifLatitude) {
        this.exifLatitude = exifLatitude;
    }

    public Double getExifLongitude() {
        return exifLongitude;
    }

    public void setExifLongitude(Double exifLongitude) {
        this.exifLongitude = exifLongitude;
    }

    public OffsetDateTime getExifCaptureTimestamp() {
        return exifCaptureTimestamp;
    }

    public void setExifCaptureTimestamp(OffsetDateTime exifCaptureTimestamp) {
        this.exifCaptureTimestamp = exifCaptureTimestamp;
    }

    public String getCameraModelSanitized() {
        return cameraModelSanitized;
    }

    public void setCameraModelSanitized(String cameraModelSanitized) {
        this.cameraModelSanitized = cameraModelSanitized;
    }

    public String getPerceptualHash() {
        return perceptualHash;
    }

    public void setPerceptualHash(String perceptualHash) {
        this.perceptualHash = perceptualHash;
    }

    public Double getGeodeticDistanceMeters() {
        return geodeticDistanceMeters;
    }

    public void setGeodeticDistanceMeters(Double geodeticDistanceMeters) {
        this.geodeticDistanceMeters = geodeticDistanceMeters;
    }

    public Boolean getIsRecycledHash() {
        return isRecycledHash;
    }

    public void setIsRecycledHash(Boolean isRecycledHash) {
        this.isRecycledHash = isRecycledHash;
    }

    public Boolean getIsTimestampContradictory() {
        return isTimestampContradictory;
    }

    public void setIsTimestampContradictory(Boolean isTimestampContradictory) {
        this.isTimestampContradictory = isTimestampContradictory;
    }

    public BigDecimal getMetadataConsistencyScore() {
        return metadataConsistencyScore;
    }

    public void setMetadataConsistencyScore(BigDecimal metadataConsistencyScore) {
        this.metadataConsistencyScore = metadataConsistencyScore;
    }

    public String getCvPredictedStage() {
        return cvPredictedStage;
    }

    public void setCvPredictedStage(String cvPredictedStage) {
        this.cvPredictedStage = cvPredictedStage;
    }

    public BigDecimal getCvConfidence() {
        return cvConfidence;
    }

    public void setCvConfidence(BigDecimal cvConfidence) {
        this.cvConfidence = cvConfidence;
    }

    public Boolean getIsStageMismatch() {
        return isStageMismatch;
    }

    public void setIsStageMismatch(Boolean isStageMismatch) {
        this.isStageMismatch = isStageMismatch;
    }

    public BigDecimal getStageClassificationScore() {
        return stageClassificationScore;
    }

    public void setStageClassificationScore(BigDecimal stageClassificationScore) {
        this.stageClassificationScore = stageClassificationScore;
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
        ProjectPhoto that = (ProjectPhoto) o;
        return id != null && Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "ProjectPhoto{" +
                "id=" + id +
                ", claimedConstructionStage='" + claimedConstructionStage + '\'' +
                ", cameraModelSanitized='" + cameraModelSanitized + '\'' +
                ", perceptualHash='" + perceptualHash + '\'' +
                ", geodeticDistanceMeters=" + geodeticDistanceMeters +
                ", isRecycledHash=" + isRecycledHash +
                ", isTimestampContradictory=" + isTimestampContradictory +
                ", cvPredictedStage='" + cvPredictedStage + '\'' +
                ", isStageMismatch=" + isStageMismatch +
                '}';
    }
}
