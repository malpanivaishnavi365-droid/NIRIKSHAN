package com.nirikshan.citizen.repository;

import com.nirikshan.citizen.entity.RequestAttachment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface RequestAttachmentRepository extends JpaRepository<RequestAttachment, UUID> {
    List<RequestAttachment> findByRequestId(UUID requestId);
    List<RequestAttachment> findByRequestIdAndModerationStatus(UUID requestId, String moderationStatus);
}
