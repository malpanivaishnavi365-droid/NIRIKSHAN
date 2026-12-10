package com.nirikshan.citizen.repository;

import com.nirikshan.citizen.entity.AssetHandoverInformation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface AssetHandoverInformationRepository extends JpaRepository<AssetHandoverInformation, UUID> {
    Optional<AssetHandoverInformation> findByProjectId(UUID projectId);
}
