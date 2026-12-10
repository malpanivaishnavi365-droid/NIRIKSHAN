package com.nirikshan.repository;

import com.nirikshan.entity.ProjectRiskAssessment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Spring Data JPA repository for ProjectRiskAssessment (project_risk_assessments table).
 */
@Repository
public interface ProjectRiskAssessmentRepository extends JpaRepository<ProjectRiskAssessment, UUID> {

    /**
     * Retrieves all historical risk assessments for a project, ordered from most recent to oldest,
     * with secondary deterministic ordering by ID descending for tie-breaking identical timestamps.
     */
    List<ProjectRiskAssessment> findByProjectIdOrderByAssessmentTimestampDescIdDesc(UUID projectId);

    /**
     * Backward-compatible alias for assessment history retrieval.
     */
    default List<ProjectRiskAssessment> findByProjectIdOrderByAssessmentTimestampDesc(UUID projectId) {
        return findByProjectIdOrderByAssessmentTimestampDescIdDesc(projectId);
    }

    /**
     * Retrieves the single most recent risk assessment for a project, with deterministic tie-breaking.
     */
    Optional<ProjectRiskAssessment> findTopByProjectIdOrderByAssessmentTimestampDescIdDesc(UUID projectId);

    /**
     * Retrieves all risk assessments for a collection of projects, ordered newest first with deterministic tie-breaking.
     */
    List<ProjectRiskAssessment> findByProjectIdInOrderByAssessmentTimestampDescIdDesc(java.util.Collection<UUID> projectIds);

    /**
     * Backward-compatible alias for latest assessment retrieval.
     */
    default Optional<ProjectRiskAssessment> findTopByProjectIdOrderByAssessmentTimestampDesc(UUID projectId) {
        return findTopByProjectIdOrderByAssessmentTimestampDescIdDesc(projectId);
    }
}
