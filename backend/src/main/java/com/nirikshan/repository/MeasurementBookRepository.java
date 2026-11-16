package com.nirikshan.repository;

import com.nirikshan.entity.MeasurementBook;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * Spring Data JPA repository for MeasurementBook (measurement_books table).
 */
@Repository
public interface MeasurementBookRepository extends JpaRepository<MeasurementBook, UUID> {

    List<MeasurementBook> findByProjectId(UUID projectId);

    List<MeasurementBook> findByMbNumber(String mbNumber);

    List<MeasurementBook> findByCustodianJeRef(String custodianJeRef);
}
