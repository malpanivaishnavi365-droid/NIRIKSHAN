package com.nirikshan.repository;

import com.nirikshan.entity.MbEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Spring Data JPA repository for MbEntry (mb_entries table).
 */
@Repository
public interface MbEntryRepository extends JpaRepository<MbEntry, UUID> {

    List<MbEntry> findByMeasurementBookId(UUID measurementBookId);

    List<MbEntry> findByItemCode(String itemCode);

    List<MbEntry> findByEntryDateBetween(LocalDate startDate, LocalDate endDate);
}
