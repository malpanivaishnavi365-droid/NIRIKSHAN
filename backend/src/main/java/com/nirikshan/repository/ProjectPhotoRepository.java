package com.nirikshan.repository;

import com.nirikshan.entity.ProjectPhoto;
import org.springframework.data.jpa.repository.JpaRepository;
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

    List<ProjectPhoto> findByProjectId(UUID projectId);

    List<ProjectPhoto> findByBillId(UUID billId);

    List<ProjectPhoto> findByPerceptualHash(String perceptualHash);
}
