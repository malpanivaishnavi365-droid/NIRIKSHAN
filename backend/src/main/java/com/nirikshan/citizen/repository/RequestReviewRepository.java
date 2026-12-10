package com.nirikshan.citizen.repository;

import com.nirikshan.citizen.entity.RequestReview;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface RequestReviewRepository extends JpaRepository<RequestReview, UUID> {
    List<RequestReview> findByRequestIdOrderByReviewedAtDesc(UUID requestId);
}
