package com.nirikshan.repository;

import com.nirikshan.entity.SourceImportBatch;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Spring Data JPA repository for SourceImportBatch.
 */
@Repository
public interface SourceImportBatchRepository extends JpaRepository<SourceImportBatch, UUID> {

    Optional<SourceImportBatch> findByBatchReference(String batchReference);

    List<SourceImportBatch> findByStatus(String status);

    List<SourceImportBatch> findBySourceSystem(String sourceSystem);
}
