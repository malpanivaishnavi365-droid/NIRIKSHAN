package com.nirikshan.repository;

import com.nirikshan.entity.ContractorRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * Spring Data JPA repository for ContractorRecord (contractor_records table).
 */
@Repository
public interface ContractorRecordRepository extends JpaRepository<ContractorRecord, UUID> {

    List<ContractorRecord> findByReportedNameContainingIgnoreCase(String reportedName);

    List<ContractorRecord> findByReportingAgencyId(UUID reportingAgencyId);
}
