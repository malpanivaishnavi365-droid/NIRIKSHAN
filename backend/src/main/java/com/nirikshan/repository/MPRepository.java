package com.nirikshan.repository;

import com.nirikshan.entity.MP;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * Spring Data JPA repository for MP (members_of_parliament).
 */
@Repository
public interface MPRepository extends JpaRepository<MP, UUID> {

    List<MP> findByHouse(String house);

    List<MP> findByConstituencyId(UUID constituencyId);

    List<MP> findByNodalDistrict(String nodalDistrict);

    List<MP> findByFullNameContainingIgnoreCase(String fullName);
}
