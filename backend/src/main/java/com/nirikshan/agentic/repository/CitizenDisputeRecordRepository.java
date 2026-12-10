package com.nirikshan.agentic.repository;

import com.nirikshan.agentic.entity.CitizenDisputeRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface CitizenDisputeRecordRepository extends JpaRepository<CitizenDisputeRecord, UUID> {
    List<CitizenDisputeRecord> findByRoutedToDistrictIgnoreCaseOrderByCreatedAtDesc(String district);
    List<CitizenDisputeRecord> findAllByOrderByCreatedAtDesc();
}
