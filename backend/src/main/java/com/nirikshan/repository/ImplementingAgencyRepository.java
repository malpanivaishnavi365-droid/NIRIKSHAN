package com.nirikshan.repository;

import com.nirikshan.entity.ImplementingAgency;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * Spring Data JPA repository for ImplementingAgency.
 */
@Repository
public interface ImplementingAgencyRepository extends JpaRepository<ImplementingAgency, UUID> {

    List<ImplementingAgency> findByState(String state);

    List<ImplementingAgency> findByDistrictAndState(String district, String state);

    List<ImplementingAgency> findByAgencyType(String agencyType);
}
