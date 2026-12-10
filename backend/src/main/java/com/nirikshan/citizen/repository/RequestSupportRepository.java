package com.nirikshan.citizen.repository;

import com.nirikshan.citizen.entity.RequestSupport;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface RequestSupportRepository extends JpaRepository<RequestSupport, UUID> {
    boolean existsByRequestIdAndSupporterFingerprintHash(UUID requestId, String supporterFingerprintHash);
    long countByRequestId(UUID requestId);
}
