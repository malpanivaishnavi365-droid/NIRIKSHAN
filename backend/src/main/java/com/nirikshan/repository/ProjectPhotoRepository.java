package com.nirikshan.repository;

import com.nirikshan.entity.ProjectPhoto;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Spring Data JPA repository for ProjectPhoto (project_photos table).
 */
@Repository
public interface ProjectPhotoRepository extends JpaRepository<ProjectPhoto, UUID> {

    Optional<ProjectPhoto> findByEvidenceRecordId(UUID evidenceRecordId);

    /**
     * Retrieves photos for a project, eagerly loading evidence records and project associations.
     */
    @EntityGraph(attributePaths = {"evidenceRecord", "project"})
    List<ProjectPhoto> findByProjectId(UUID projectId);

    List<ProjectPhoto> findByBillId(UUID billId);

    List<ProjectPhoto> findByPerceptualHash(String perceptualHash);

    /**
     * Retrieves historical photos with non-null perceptual hash excluding the specified project.
     * Eagerly loads only the required project association, avoiding evidence records or other collections.
     */
    @EntityGraph(attributePaths = {"project"})
    @Query("SELECT p FROM ProjectPhoto p WHERE p.perceptualHash IS NOT NULL AND p.project.id <> :projectId")
    List<ProjectPhoto> findByPerceptualHashIsNotNullAndProjectIdNot(@Param("projectId") UUID projectId);

    /**
     * Bounded retrieval of historical photos with non-null perceptual hash excluding the specified project.
     * Uses Pageable to bound memory consumption in large databases.
     */
    @EntityGraph(attributePaths = {"project"})
    @Query("SELECT p FROM ProjectPhoto p WHERE p.perceptualHash IS NOT NULL AND p.project.id <> :projectId")
    List<ProjectPhoto> findByPerceptualHashIsNotNullAndProjectIdNot(@Param("projectId") UUID projectId, Pageable pageable);
}
