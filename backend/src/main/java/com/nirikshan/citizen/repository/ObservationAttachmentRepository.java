package com.nirikshan.citizen.repository;

import com.nirikshan.citizen.entity.ObservationAttachment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ObservationAttachmentRepository extends JpaRepository<ObservationAttachment, UUID> {
    List<ObservationAttachment> findByObservationId(UUID observationId);
}
