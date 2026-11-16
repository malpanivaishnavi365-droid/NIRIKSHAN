package com.nirikshan.repository;

import com.nirikshan.entity.DistrictAuthority;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Spring Data JPA repository for DistrictAuthority.
 */
@Repository
public interface DistrictAuthorityRepository extends JpaRepository<DistrictAuthority, UUID> {

    List<DistrictAuthority> findByState(String state);

    Optional<DistrictAuthority> findByDistrictNameAndState(String districtName, String state);
}
