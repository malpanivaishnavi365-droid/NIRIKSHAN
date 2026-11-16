package com.nirikshan.repository;

import com.nirikshan.entity.MilestoneBill;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * Spring Data JPA repository for MilestoneBill (milestone_bills table).
 */
@Repository
public interface MilestoneBillRepository extends JpaRepository<MilestoneBill, UUID> {

    List<MilestoneBill> findByProjectId(UUID projectId);

    List<MilestoneBill> findByBillNumber(String billNumber);

    List<MilestoneBill> findByStatus(String status);
}
