package com.nirikshan.repository;

import com.nirikshan.entity.EngineAssessmentResult;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * Spring Data JPA repository for EngineAssessmentResult (engine_assessment_results table).
 */
@Repository
public interface EngineAssessmentResultRepository extends JpaRepository<EngineAssessmentResult, UUID> {

    /**
     * Retrieves all engine results for a given risk assessment record.
     */
    List<EngineAssessmentResult> findByRiskAssessmentId(UUID riskAssessmentId);
}
