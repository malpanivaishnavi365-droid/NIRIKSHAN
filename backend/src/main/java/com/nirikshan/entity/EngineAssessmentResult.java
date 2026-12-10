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

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

/**
 * Entity representing an individual engine's assessment result for a project risk evaluation.
 * Maps to table: engine_assessment_results
 */
@Entity
@Table(name = "engine_assessment_results")
public class EngineAssessmentResult {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "risk_assessment_id", nullable = false)
    private ProjectRiskAssessment riskAssessment;

    @Column(name = "engine_name", length = 64, nullable = false)
    private String engineName;

    @Column(name = "status", length = 32, nullable = false)
    private String status;

    @Column(name = "score", precision = 5, scale = 2)
    private BigDecimal score;

    @Column(name = "confidence", precision = 4, scale = 3)
    private BigDecimal confidence;

    @Column(name = "limitations", columnDefinition = "TEXT")
    private String limitations;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "engine_metadata", columnDefinition = "jsonb")
    private String engineMetadata;

    public EngineAssessmentResult() {
    }

    public EngineAssessmentResult(
            UUID id,
            ProjectRiskAssessment riskAssessment,
            String engineName,
            String status,
            BigDecimal score,
            BigDecimal confidence,
            String limitations,
            String engineMetadata) {
        this.id = id;
        this.riskAssessment = riskAssessment;
        this.engineName = engineName;
        this.status = status;
        this.score = score;
        this.confidence = confidence;
        this.limitations = limitations;
        this.engineMetadata = engineMetadata;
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

    public ProjectRiskAssessment getRiskAssessment() {
        return riskAssessment;
    }

    public void setRiskAssessment(ProjectRiskAssessment riskAssessment) {
        this.riskAssessment = riskAssessment;
    }

    public String getEngineName() {
        return engineName;
    }

    public void setEngineName(String engineName) {
        this.engineName = engineName;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public BigDecimal getScore() {
        return score;
    }

    public void setScore(BigDecimal score) {
        this.score = score;
    }

    public BigDecimal getConfidence() {
        return confidence;
    }

    public void setConfidence(BigDecimal confidence) {
        this.confidence = confidence;
    }

    public String getLimitations() {
        return limitations;
    }

    public void setLimitations(String limitations) {
        this.limitations = limitations;
    }

    public String getEngineMetadata() {
        return engineMetadata;
    }

    public void setEngineMetadata(String engineMetadata) {
        this.engineMetadata = engineMetadata;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        EngineAssessmentResult that = (EngineAssessmentResult) o;
        return id != null && Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "EngineAssessmentResult{" +
                "id=" + id +
                ", engineName='" + engineName + '\'' +
                ", status='" + status + '\'' +
                ", score=" + score +
                ", confidence=" + confidence +
                '}';
    }
}
