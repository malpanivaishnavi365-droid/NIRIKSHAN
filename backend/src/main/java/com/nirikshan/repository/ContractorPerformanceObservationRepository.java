package com.nirikshan.repository;

import com.nirikshan.entity.ContractorPerformanceObservation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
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

    @Query("SELECT o FROM ContractorPerformanceObservation o LEFT JOIN FETCH o.project p WHERE o.contractor.id = :contractorId")
    List<ContractorPerformanceObservation> findByContractorIdWithProject(@Param("contractorId") UUID contractorId);

    @Query("SELECT o FROM ContractorPerformanceObservation o JOIN FETCH o.project p WHERE o.contractor.id = :contractorId " +
           "AND LOWER(p.district) = LOWER(:district) AND LOWER(p.state) = LOWER(:state)")
    List<ContractorPerformanceObservation> findByContractorIdAndDistrictAndState(
            @Param("contractorId") UUID contractorId,
            @Param("district") String district,
            @Param("state") String state);

    @Query("SELECT o FROM ContractorPerformanceObservation o JOIN FETCH o.project p WHERE o.contractor.id = :contractorId " +
           "AND LOWER(p.state) = LOWER(:state)")
    List<ContractorPerformanceObservation> findByContractorIdAndState(
            @Param("contractorId") UUID contractorId,
            @Param("state") String state);
}
