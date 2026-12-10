package com.nirikshan.citizen.repository;

import com.nirikshan.citizen.entity.RequestStatusHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface RequestStatusHistoryRepository extends JpaRepository<RequestStatusHistory, UUID> {
    List<RequestStatusHistory> findByRequestIdOrderByChangedAtDesc(UUID requestId);
}
