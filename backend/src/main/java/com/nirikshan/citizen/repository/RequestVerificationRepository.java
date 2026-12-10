package com.nirikshan.citizen.repository;

import com.nirikshan.citizen.entity.RequestVerification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface RequestVerificationRepository extends JpaRepository<RequestVerification, UUID> {
    List<RequestVerification> findByRequestIdOrderByVerifiedAtDesc(UUID requestId);
}
