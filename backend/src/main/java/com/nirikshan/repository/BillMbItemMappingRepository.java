package com.nirikshan.repository;

import com.nirikshan.entity.BillMbItemMapping;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * Spring Data JPA repository for BillMbItemMapping (bill_mb_item_mappings table).
 * Supports allocation-aware M:N reconciliation queries between Bill Items and MB Entries.
 */
@Repository
public interface BillMbItemMappingRepository extends JpaRepository<BillMbItemMapping, UUID> {

    List<BillMbItemMapping> findByBillItemId(UUID billItemId);

    List<BillMbItemMapping> findByMbEntryId(UUID mbEntryId);
}
