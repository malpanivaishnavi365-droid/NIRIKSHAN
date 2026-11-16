package com.nirikshan.repository;

import com.nirikshan.entity.ContractorPerformanceObservation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * Spring Data JPA repository for ContractorPerformanceObservation (contractor_performance_observations table).
 */
@Repository
public interface ContractorPerformanceObservationRepository extends JpaRepository<ContractorPerformanceObservation, UUID> {

    List<ContractorPerformanceObservation> findByContractorId(UUID contractorId);

    List<ContractorPerformanceObservation> findByProjectId(UUID projectId);

    List<ContractorPerformanceObservation> findByObservationType(String observationType);
}
