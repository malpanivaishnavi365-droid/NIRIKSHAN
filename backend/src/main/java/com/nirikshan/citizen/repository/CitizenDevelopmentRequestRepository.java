package com.nirikshan.citizen.repository;

import com.nirikshan.citizen.entity.CitizenDevelopmentRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface CitizenDevelopmentRequestRepository extends JpaRepository<CitizenDevelopmentRequest, UUID> {

    Optional<CitizenDevelopmentRequest> findByReferenceId(String referenceId);

    @Query("""
        SELECT r FROM CitizenDevelopmentRequest r
        WHERE r.moderationStatus = 'APPROVED_FOR_PUBLIC'
          AND (CAST(:district AS string) IS NULL OR LOWER(r.district) = LOWER(CAST(:district AS string)))
          AND (CAST(:category AS string) IS NULL OR LOWER(r.category) = LOWER(CAST(:category AS string)))
          AND (CAST(:status AS string) IS NULL OR LOWER(r.status) = LOWER(CAST(:status AS string)))
        ORDER BY r.createdAt DESC
    """)
    Page<CitizenDevelopmentRequest> findPublicApproved(
            @Param("district") String district,
            @Param("category") String category,
            @Param("status") String status,
            Pageable pageable);

    @Query("""
        SELECT r FROM CitizenDevelopmentRequest r
        WHERE (CAST(:state AS string) IS NULL OR LOWER(r.state) = LOWER(CAST(:state AS string)))
          AND (CAST(:district AS string) IS NULL OR LOWER(r.district) = LOWER(CAST(:district AS string)))
          AND (CAST(:status AS string) IS NULL OR LOWER(r.status) = LOWER(CAST(:status AS string)))
        ORDER BY r.createdAt DESC
    """)
    Page<CitizenDevelopmentRequest> findForJurisdiction(
            @Param("state") String state,
            @Param("district") String district,
            @Param("status") String status,
            Pageable pageable);
}
