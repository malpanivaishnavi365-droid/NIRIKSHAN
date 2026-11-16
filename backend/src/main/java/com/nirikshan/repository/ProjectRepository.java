package com.nirikshan.repository;

import com.nirikshan.entity.Project;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Spring Data JPA repository for Project (projects table).
 */
@Repository
public interface ProjectRepository extends JpaRepository<Project, UUID> {

    Optional<Project> findByWorkCode(String workCode);

    List<Project> findByConstituencyId(UUID constituencyId);

    List<Project> findByMpId(UUID mpId);

    List<Project> findByDistrictAndState(String district, String state);

    List<Project> findByStatus(String status);
}
