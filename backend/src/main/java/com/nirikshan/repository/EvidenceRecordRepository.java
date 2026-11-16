package com.nirikshan.repository;

import com.nirikshan.entity.EvidenceRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * Spring Data JPA repository for EvidenceRecord (evidence_records table).
 */
@Repository
public interface EvidenceRecordRepository extends JpaRepository<EvidenceRecord, UUID> {

    List<EvidenceRecord> findByProjectId(UUID projectId);

    List<EvidenceRecord> findByEvidenceType(String evidenceType);

    List<EvidenceRecord> findBySha256Hash(String sha256Hash);
}
