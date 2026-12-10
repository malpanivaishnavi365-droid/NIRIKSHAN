package com.nirikshan.agentic.repository;

import com.nirikshan.agentic.entity.SlaPredictionRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface SlaPredictionRecordRepository extends JpaRepository<SlaPredictionRecord, UUID> {}
