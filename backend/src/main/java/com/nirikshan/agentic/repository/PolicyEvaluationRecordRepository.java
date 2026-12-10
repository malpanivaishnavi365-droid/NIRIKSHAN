package com.nirikshan.agentic.repository;

import com.nirikshan.agentic.entity.PolicyEvaluationRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface PolicyEvaluationRecordRepository extends JpaRepository<PolicyEvaluationRecord, UUID> {}
