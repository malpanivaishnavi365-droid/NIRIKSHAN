package com.nirikshan.citizen.repository;

import com.nirikshan.citizen.entity.ProjectPublicVerification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ProjectPublicVerificationRepository extends JpaRepository<ProjectPublicVerification, UUID> {
    Optional<ProjectPublicVerification> findByProjectId(UUID projectId);
}
