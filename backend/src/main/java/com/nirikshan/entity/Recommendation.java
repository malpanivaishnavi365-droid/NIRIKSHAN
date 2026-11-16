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
import java.util.Objects;
import java.util.UUID;

/**
 * Entity representing an official MP recommendation letter for a project.
 * Maps to table: recommendations
 */
@Entity
@Table(name = "recommendations")
public class Recommendation {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "source_record_ref")
    private ImportedSourceRecord sourceRecordRef;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "mp_id", nullable = false)
    private MP mp;

    @Column(name = "recommendation_letter_ref", length = 128)
    private String recommendationLetterRef;

    @Column(name = "recommended_amount", precision = 14, scale = 2, nullable = false)
    private BigDecimal recommendedAmount;

    @Column(name = "recommendation_date", nullable = false)
    private LocalDate recommendationDate;

    @Column(name = "priority_order")
    private Integer priorityOrder = 1;

    public Recommendation() {
    }

    public Recommendation(UUID id, Project project, MP mp, BigDecimal recommendedAmount, LocalDate recommendationDate) {
        this.id = id;
        this.project = project;
        this.mp = mp;
        this.recommendedAmount = recommendedAmount;
        this.recommendationDate = recommendationDate;
        this.priorityOrder = 1;
    }

    @PrePersist
    public void prePersist() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
        if (this.priorityOrder == null) {
            this.priorityOrder = 1;
        }
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public ImportedSourceRecord getSourceRecordRef() {
        return sourceRecordRef;
    }

    public void setSourceRecordRef(ImportedSourceRecord sourceRecordRef) {
        this.sourceRecordRef = sourceRecordRef;
    }

    public Project getProject() {
        return project;
    }

    public void setProject(Project project) {
        this.project = project;
    }

    public MP getMp() {
        return mp;
    }

    public void setMp(MP mp) {
        this.mp = mp;
    }

    public String getRecommendationLetterRef() {
        return recommendationLetterRef;
    }

    public void setRecommendationLetterRef(String recommendationLetterRef) {
        this.recommendationLetterRef = recommendationLetterRef;
    }

    public BigDecimal getRecommendedAmount() {
        return recommendedAmount;
    }

    public void setRecommendedAmount(BigDecimal recommendedAmount) {
        this.recommendedAmount = recommendedAmount;
    }

    public LocalDate getRecommendationDate() {
        return recommendationDate;
    }

    public void setRecommendationDate(LocalDate recommendationDate) {
        this.recommendationDate = recommendationDate;
    }

    public Integer getPriorityOrder() {
        return priorityOrder;
    }

    public void setPriorityOrder(Integer priorityOrder) {
        this.priorityOrder = priorityOrder;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Recommendation that = (Recommendation) o;
        return id != null && Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "Recommendation{" +
                "id=" + id +
                ", recommendationLetterRef='" + recommendationLetterRef + '\'' +
                ", recommendedAmount=" + recommendedAmount +
                ", recommendationDate=" + recommendationDate +
                ", priorityOrder=" + priorityOrder +
                '}';
    }
}
