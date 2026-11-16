package com.nirikshan;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * NIRIKSHAN Core Backend Application Entry Point.
 * 
 * Provides centralized eSAKSHI record harmonization, evidence management,
 * scheduled batch priority assessments, and synchronous orchestration
 * with the stateless Python AI microservice.
 */
@SpringBootApplication
@EnableScheduling
public class NirikshanApplication {

    public static void main(String[] args) {
        SpringApplication.run(NirikshanApplication.class, args);
    }
}
