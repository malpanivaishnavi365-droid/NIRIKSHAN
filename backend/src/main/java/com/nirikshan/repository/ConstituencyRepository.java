package com.nirikshan.repository;

import com.nirikshan.entity.Constituency;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Spring Data JPA repository for Constituency.
 */
@Repository
public interface ConstituencyRepository extends JpaRepository<Constituency, UUID> {

    List<Constituency> findByState(String state);

    Optional<Constituency> findByNameAndState(String name, String state);

    List<Constituency> findByHouseType(String houseType);
}
