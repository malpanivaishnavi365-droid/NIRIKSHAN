package com.nirikshan.repository;

import com.nirikshan.entity.FieldInspectionReport;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * Spring Data JPA repository for FieldInspectionReport (field_inspection_reports table).
 */
@Repository
public interface FieldInspectionReportRepository extends JpaRepository<FieldInspectionReport, UUID> {

    List<FieldInspectionReport> findByProjectIdOrderByInspectionDateDesc(UUID projectId);

    List<FieldInspectionReport> findByInspectingOfficerRef(String inspectingOfficerRef);
}
