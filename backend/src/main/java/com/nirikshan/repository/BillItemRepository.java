package com.nirikshan.repository;

import com.nirikshan.entity.BillItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * Spring Data JPA repository for BillItem (bill_items table).
 */
@Repository
public interface BillItemRepository extends JpaRepository<BillItem, UUID> {

    List<BillItem> findByBillId(UUID billId);
}
