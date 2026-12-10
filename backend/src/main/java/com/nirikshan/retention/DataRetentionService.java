package com.nirikshan.retention;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Service managing data retention policies and legal hold metadata.
 *
 * POLICY RULE: Never automatically deletes real government records. Provides dry-run
 * assessments of records eligible for archival under configurable retention windows,
 * subject to competent authority approval.
 */
@Service
public class DataRetentionService {

    private static final Logger log = LoggerFactory.getLogger(DataRetentionService.class);

    // Projects under administrative or judicial hold are immune to retention purges
    private final Set<String> administrativeHolds = ConcurrentHashMap.newKeySet();

    public record RetentionPolicy(
            String dataCategory,
            int retentionYears,
            boolean requiresCompetentAuthoritySignoff,
            String statutoryBasis
    ) {}

    public record RetentionDryRunReport(
            Instant evaluatedAtUtc,
            List<RetentionPolicy> activePolicies,
            int projectsUnderLegalHold,
            int recordsEligibleForArchival,
            int recordsDeleted, // STRICTLY ZERO in dry-run
            String disclaimer
    ) {}

    public static final List<RetentionPolicy> STANDARD_POLICIES = List.of(
            new RetentionPolicy("EVIDENCE_PHOTOS", 10, true, "MoSPI MPLADS Guidelines Section 5.3"),
            new RetentionPolicy("MEASUREMENT_BOOKS", 15, true, "CPWD Works Manual Para 10.2"),
            new RetentionPolicy("MILESTONE_BILLS", 12, true, "General Financial Rules (GFR) Rule 311"),
            new RetentionPolicy("AUDIT_LOGS", 20, true, "National Archives of India Public Records Act 1993")
    );

    public void setAdministrativeHold(String projectId, boolean holdActive) {
        if (projectId != null && !projectId.isBlank()) {
            if (holdActive) {
                administrativeHolds.add(projectId.trim());
                log.info("LEGAL_HOLD_APPLIED: projectId={}", projectId);
            } else {
                administrativeHolds.remove(projectId.trim());
                log.info("LEGAL_HOLD_RELEASED: projectId={}", projectId);
            }
        }
    }

    public boolean isUnderAdministrativeHold(String projectId) {
        return projectId != null && administrativeHolds.contains(projectId.trim());
    }

    public RetentionDryRunReport executeDryRunAssessment() {
        return new RetentionDryRunReport(
                Instant.now(),
                STANDARD_POLICIES,
                administrativeHolds.size(),
                0, // 0 records eligible in clean demo baseline
                0, // Strictly 0: deletions prohibited without manual signoff
                "DRY-RUN ONLY: NIRIKSHAN retention engine never performs automated deletions. " +
                "Archival requires explicit authorization from the Ministry Competent Authority."
        );
    }
}
