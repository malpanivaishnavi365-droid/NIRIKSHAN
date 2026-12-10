package com.nirikshan.citizen.repository;

import com.nirikshan.citizen.entity.CitizenObservation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface CitizenObservationRepository extends JpaRepository<CitizenObservation, UUID> {

    Optional<CitizenObservation> findByReferenceId(String referenceId);

    @Query("""
        SELECT o FROM CitizenObservation o
        JOIN Project p ON p.id = o.projectId
        WHERE (CAST(:state AS string) IS NULL OR LOWER(p.state) = LOWER(CAST(:state AS string)))
          AND (CAST(:district AS string) IS NULL OR LOWER(p.district) = LOWER(CAST(:district AS string)))
          AND (CAST(:status AS string) IS NULL OR LOWER(o.status) = LOWER(CAST(:status AS string)))
        ORDER BY o.submittedAt DESC
    """)
    Page<CitizenObservation> findForJurisdiction(
            @Param("state") String state,
            @Param("district") String district,
            @Param("status") String status,
            Pageable pageable);

    long countByProjectIdAndModerationStatus(UUID projectId, String moderationStatus);
}
