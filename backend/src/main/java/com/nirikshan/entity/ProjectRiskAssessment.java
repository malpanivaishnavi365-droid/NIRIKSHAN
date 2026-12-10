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
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Entity representing an immutable historical risk assessment of an MPLADS project.
 * Maps to table: project_risk_assessments
 */
@Entity
@Table(name = "project_risk_assessments")
public class ProjectRiskAssessment {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @Column(name = "assessment_timestamp", nullable = false)
    private OffsetDateTime assessmentTimestamp;

    @Column(name = "model_version", length = 32, nullable = false)
    private String modelVersion;

    @Column(name = "verification_priority_score", precision = 5, scale = 2)
    private BigDecimal verificationPriorityScore;

    @Column(name = "priority_level", length = 32, nullable = false)
    private String priorityLevel;

    @Column(name = "data_completeness_index", precision = 4, scale = 3, nullable = false)
    private BigDecimal dataCompletenessIndex;

    @Column(name = "completeness_status", length = 64, nullable = false)
    private String completenessStatus;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "primary_risk_factors", columnDefinition = "jsonb", nullable = false)
    private String primaryRiskFactors;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "suggested_field_checkpoints", columnDefinition = "jsonb", nullable = false)
    private String suggestedFieldCheckpoints;

    @OneToMany(mappedBy = "riskAssessment", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<EngineAssessmentResult> engineResults = new ArrayList<>();

    public ProjectRiskAssessment() {
    }

    public ProjectRiskAssessment(
            UUID id,
            Project project,
            OffsetDateTime assessmentTimestamp,
            String modelVersion,
            BigDecimal verificationPriorityScore,
            String priorityLevel,
            BigDecimal dataCompletenessIndex,
            String completenessStatus,
            String primaryRiskFactors,
            String suggestedFieldCheckpoints) {
        this.id = id;
        this.project = project;
        this.assessmentTimestamp = assessmentTimestamp;
        this.modelVersion = modelVersion;
        this.verificationPriorityScore = verificationPriorityScore;
        this.priorityLevel = priorityLevel;
        this.dataCompletenessIndex = dataCompletenessIndex;
        this.completenessStatus = completenessStatus;
        this.primaryRiskFactors = primaryRiskFactors;
        this.suggestedFieldCheckpoints = suggestedFieldCheckpoints;
    }

    @PrePersist
    public void prePersist() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
        if (this.assessmentTimestamp == null) {
            this.assessmentTimestamp = OffsetDateTime.now();
        }
    }

    public void addEngineResult(EngineAssessmentResult result) {
        if (result != null) {
            this.engineResults.add(result);
            result.setRiskAssessment(this);
        }
    }

    public void removeEngineResult(EngineAssessmentResult result) {
        if (result != null) {
            this.engineResults.remove(result);
            result.setRiskAssessment(null);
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

    public OffsetDateTime getAssessmentTimestamp() {
        return assessmentTimestamp;
    }

    public void setAssessmentTimestamp(OffsetDateTime assessmentTimestamp) {
        this.assessmentTimestamp = assessmentTimestamp;
    }

    public String getModelVersion() {
        return modelVersion;
    }

    public void setModelVersion(String modelVersion) {
        this.modelVersion = modelVersion;
    }

    public BigDecimal getVerificationPriorityScore() {
        return verificationPriorityScore;
    }

    public void setVerificationPriorityScore(BigDecimal verificationPriorityScore) {
        this.verificationPriorityScore = verificationPriorityScore;
    }

    public String getPriorityLevel() {
        return priorityLevel;
    }

    public void setPriorityLevel(String priorityLevel) {
        this.priorityLevel = priorityLevel;
    }

    public BigDecimal getDataCompletenessIndex() {
        return dataCompletenessIndex;
    }

    public void setDataCompletenessIndex(BigDecimal dataCompletenessIndex) {
        this.dataCompletenessIndex = dataCompletenessIndex;
    }

    public String getCompletenessStatus() {
        return completenessStatus;
    }

    public void setCompletenessStatus(String completenessStatus) {
        this.completenessStatus = completenessStatus;
    }

    public String getPrimaryRiskFactors() {
        return primaryRiskFactors;
    }

    public void setPrimaryRiskFactors(String primaryRiskFactors) {
        this.primaryRiskFactors = primaryRiskFactors;
    }

    public String getSuggestedFieldCheckpoints() {
        return suggestedFieldCheckpoints;
    }

    public void setSuggestedFieldCheckpoints(String suggestedFieldCheckpoints) {
        this.suggestedFieldCheckpoints = suggestedFieldCheckpoints;
    }

    public List<EngineAssessmentResult> getEngineResults() {
        return engineResults;
    }

    public void setEngineResults(List<EngineAssessmentResult> engineResults) {
        this.engineResults = engineResults != null ? engineResults : new ArrayList<>();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ProjectRiskAssessment that = (ProjectRiskAssessment) o;
        return id != null && Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "ProjectRiskAssessment{" +
                "id=" + id +
                ", projectId=" + (project != null ? project.getId() : null) +
                ", assessmentTimestamp=" + assessmentTimestamp +
                ", modelVersion='" + modelVersion + '\'' +
                ", verificationPriorityScore=" + verificationPriorityScore +
                ", priorityLevel='" + priorityLevel + '\'' +
                ", dataCompletenessIndex=" + dataCompletenessIndex +
                ", completenessStatus='" + completenessStatus + '\'' +
                '}';
    }
}
