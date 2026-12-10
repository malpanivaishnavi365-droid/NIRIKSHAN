package com.nirikshan.repository;

import com.nirikshan.entity.WorkOrder;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * Spring Data JPA repository for WorkOrder (work_orders table).
 */
@Repository
public interface WorkOrderRepository extends JpaRepository<WorkOrder, UUID> {

    List<WorkOrder> findByWorkOrderNumber(String workOrderNumber);

    /**
     * Retrieves work orders for a project, eagerly loading contractor records to prevent LazyInitializationException.
     */
    @EntityGraph(attributePaths = {"contractor"})
    List<WorkOrder> findByProjectId(UUID projectId);

    List<WorkOrder> findByContractorId(UUID contractorId);

    @Query("SELECT wo FROM WorkOrder wo LEFT JOIN FETCH wo.project p WHERE wo.contractor.id = :contractorId")
    List<WorkOrder> findByContractorIdWithProject(@Param("contractorId") UUID contractorId);

    @Query("SELECT wo FROM WorkOrder wo JOIN FETCH wo.project p WHERE wo.contractor.id = :contractorId " +
           "AND LOWER(p.district) = LOWER(:district) AND LOWER(p.state) = LOWER(:state)")
    List<WorkOrder> findByContractorIdAndDistrictAndState(
            @Param("contractorId") UUID contractorId,
            @Param("district") String district,
            @Param("state") String state);

    @Query("SELECT wo FROM WorkOrder wo JOIN FETCH wo.project p WHERE wo.contractor.id = :contractorId " +
           "AND LOWER(p.state) = LOWER(:state)")
    List<WorkOrder> findByContractorIdAndState(
            @Param("contractorId") UUID contractorId,
            @Param("state") String state);
}
