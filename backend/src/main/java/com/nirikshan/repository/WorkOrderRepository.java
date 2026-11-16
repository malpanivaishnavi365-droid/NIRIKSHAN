package com.nirikshan.repository;

import com.nirikshan.entity.WorkOrder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * Spring Data JPA repository for WorkOrder (work_orders table).
 */
@Repository
public interface WorkOrderRepository extends JpaRepository<WorkOrder, UUID> {

    List<WorkOrder> findByWorkOrderNumber(String workOrderNumber);

    List<WorkOrder> findByProjectId(UUID projectId);

    List<WorkOrder> findByContractorId(UUID contractorId);
}
