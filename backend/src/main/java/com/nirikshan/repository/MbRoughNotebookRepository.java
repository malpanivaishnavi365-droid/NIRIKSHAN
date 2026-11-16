package com.nirikshan.repository;

import com.nirikshan.entity.MbRoughNotebook;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * Spring Data JPA repository for MbRoughNotebook (mb_rough_notebooks table).
 * Also manages dependent RoughNote child records via aggregate cascading.
 */
@Repository
public interface MbRoughNotebookRepository extends JpaRepository<MbRoughNotebook, UUID> {

    List<MbRoughNotebook> findByProjectId(UUID projectId);

    List<MbRoughNotebook> findByNotebookNumber(String notebookNumber);
}
