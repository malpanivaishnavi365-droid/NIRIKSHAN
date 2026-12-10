package com.nirikshan.repository;

import com.nirikshan.entity.Project;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Spring Data JPA repository for Project (projects table).
 */
@Repository
public interface ProjectRepository extends JpaRepository<Project, UUID>, JpaSpecificationExecutor<Project> {

    Optional<Project> findByWorkCode(String workCode);

    List<Project> findByConstituencyId(UUID constituencyId);

    List<Project> findByMpId(UUID mpId);

    List<Project> findByDistrictAndState(String district, String state);

    Page<Project> findByDistrictAndState(String district, String state, Pageable pageable);

    List<Project> findByState(String state);

    Page<Project> findByState(String state, Pageable pageable);

    List<Project> findByStatus(String status);

    @Query("SELECT new com.nirikshan.repository.ProjectGeographicScope(p.id, p.district, p.state) FROM Project p WHERE p.id = :id")
    Optional<ProjectGeographicScope> findGeographicScopeById(@Param("id") UUID id);
}
