package com.nirikshan.repository;

import com.nirikshan.entity.SanctionOrder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * Spring Data JPA repository for SanctionOrder (sanction_orders table).
 */
@Repository
public interface SanctionOrderRepository extends JpaRepository<SanctionOrder, UUID> {

    List<SanctionOrder> findByProjectId(UUID projectId);

    List<SanctionOrder> findByAsNumber(String asNumber);

    List<SanctionOrder> findByFsNumber(String fsNumber);
}
