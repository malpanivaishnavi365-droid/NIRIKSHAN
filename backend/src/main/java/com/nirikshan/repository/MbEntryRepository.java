package com.nirikshan.repository;

import com.nirikshan.entity.MbEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Spring Data JPA repository for MbEntry (mb_entries table).
 */
@Repository
public interface MbEntryRepository extends JpaRepository<MbEntry, UUID> {

    List<MbEntry> findByMeasurementBookId(UUID measurementBookId);

    /**
     * Bulk-fetches measurement book entries for multiple measurement books in a single query,
     * eliminating 1+N iteration loops.
     */
    List<MbEntry> findByMeasurementBookIdIn(Collection<UUID> measurementBookIds);

    List<MbEntry> findByItemCode(String itemCode);

    List<MbEntry> findByEntryDateBetween(LocalDate startDate, LocalDate endDate);
}
