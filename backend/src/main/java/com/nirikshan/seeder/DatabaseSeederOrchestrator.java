package com.nirikshan.seeder;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * Orchestrator coordinating the ordered ingestion of synthetic data across domain boundaries.
 *
 * Execution is explicitly opt-in: it will NOT automatically seed data upon application startup
 * unless 'nirikshan.seeder.auto-run' is explicitly set to true.
 *
 * Project tree transactions are delegated through the Spring-managed ProjectTreeSeederService
 * bean to ensure isolated REQUIRES_NEW transaction proxies are honored.
 */
@Component
public class DatabaseSeederOrchestrator implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DatabaseSeederOrchestrator.class);

    public static class SeedingReport {
        private final long durationMillis;
        private final int totalProjects;
        private final int insertedCount;
        private final int safeSkipCount;
        private final int haltedCount;
        private final List<ProjectTreeSeederService.SeederOutcome> outcomes;

        public SeedingReport(long durationMillis, int totalProjects, int insertedCount,
                             int safeSkipCount, int haltedCount,
                             List<ProjectTreeSeederService.SeederOutcome> outcomes) {
            this.durationMillis = durationMillis;
            this.totalProjects = totalProjects;
            this.insertedCount = insertedCount;
            this.safeSkipCount = safeSkipCount;
            this.haltedCount = haltedCount;
            this.outcomes = outcomes;
        }

        public long getDurationMillis() { return durationMillis; }
        public int getTotalProjects() { return totalProjects; }
        public int getInsertedCount() { return insertedCount; }
        public int getSafeSkipCount() { return safeSkipCount; }
        public int getHaltedCount() { return haltedCount; }
        public List<ProjectTreeSeederService.SeederOutcome> getOutcomes() { return outcomes; }

        public boolean isSuccess() {
            return haltedCount == 0;
        }

        @Override
        public String toString() {
            return String.format("SeedingReport [Total: %d, Inserted: %d, SafeSkip: %d, Halted: %d, Duration: %d ms]",
                    totalProjects, insertedCount, safeSkipCount, haltedCount, durationMillis);
        }
    }

    private final SyntheticEntityFactory entityFactory;
    private final ProjectTreeSeederService projectTreeSeederService;

    @Value("${nirikshan.seeder.auto-run:false}")
    private boolean autoRun;

    @Value("${nirikshan.seeder.fixtures-path:../synthetic-data/fixtures}")
    private String fixturesPathProperty;

    @Value("${nirikshan.seeder.failure-policy:STOP_ON_FIRST_FAILURE}")
    private String failurePolicy;

    public DatabaseSeederOrchestrator(SyntheticEntityFactory entityFactory,
                                      ProjectTreeSeederService projectTreeSeederService) {
        this.entityFactory = entityFactory;
        this.projectTreeSeederService = projectTreeSeederService;
    }

    @Override
    public void run(String... args) throws Exception {
        if (!autoRun) {
            log.info("DatabaseSeederOrchestrator is inactive (nirikshan.seeder.auto-run is false). Seeding skipped by default.");
            return;
        }

        Path fixturesDir = resolveFixturesDirectory();
        log.info("Auto-run enabled. Triggering synthetic database seeding from: {}", fixturesDir);
        seedFromDirectory(fixturesDir);
    }

    /**
     * Resolves the authoritative directory containing the synthetic JSON fixtures.
     * Evaluates in order:
     * 1. NIRIKSHAN_FIXTURES_DIR (system property or environment variable)
     * 2. Configured property 'nirikshan.seeder.fixtures-path'
     * 3. Current working directory relative './synthetic-data/fixtures' (e.g. workspace root)
     * 4. Parent directory relative '../synthetic-data/fixtures' (e.g. backend directory)
     *
     * @return validated Path pointing to an existing directory with required JSON fixtures
     * @throws IllegalStateException if no valid fixture directory is found
     */
    public Path resolveFixturesDirectory() {
        List<Path> candidates = new ArrayList<>();

        String envDir = System.getProperty("NIRIKSHAN_FIXTURES_DIR");
        if (envDir == null || envDir.isBlank()) {
            envDir = System.getenv("NIRIKSHAN_FIXTURES_DIR");
        }
        if (envDir != null && !envDir.isBlank()) {
            candidates.add(Paths.get(envDir));
        }

        if (fixturesPathProperty != null && !fixturesPathProperty.isBlank()) {
            candidates.add(Paths.get(fixturesPathProperty));
        }

        candidates.add(Paths.get("./synthetic-data/fixtures"));
        candidates.add(Paths.get("../synthetic-data/fixtures"));

        for (Path candidate : candidates) {
            if (isValidFixturesDirectory(candidate)) {
                Path normalized = candidate.toAbsolutePath().normalize();
                log.info("Resolved valid synthetic fixtures directory: {}", normalized);
                return normalized;
            }
        }

        throw new IllegalStateException("No valid synthetic fixtures directory found containing required JSON files. Checked: " + candidates);
    }

    private boolean isValidFixturesDirectory(Path dir) {
        if (!Files.isDirectory(dir)) {
            return false;
        }
        String[] requiredFiles = {
                "projects.json",
                "measurement_books.json",
                "mb_entries.json",
                "bills.json",
                "bill_mb_item_mappings.json",
                "evidence_records.json",
                "field_inspection_reports.json"
        };
        for (String file : requiredFiles) {
            if (!Files.isRegularFile(dir.resolve(file))) {
                return false;
            }
        }
        return true;
    }

    /**
     * Executes seeding from the specified fixtures directory.
     *
     * @param fixturesDir directory containing synthetic JSON fixtures
     * @return SeedingReport summarizing execution counts and status
     * @throws Exception if fixture loading fails
     */
    public SeedingReport seedFromDirectory(Path fixturesDir) throws Exception {
        long startTime = System.currentTimeMillis();
        log.info("Starting ordered synthetic data seeding orchestrator from: {}", fixturesDir);

        List<SyntheticEntityFactory.ProjectTreeData> trees = entityFactory.loadProjectTrees(fixturesDir);
        log.info("Loaded {} project trees from fixtures. Beginning transactional ingestion...", trees.size());

        List<ProjectTreeSeederService.SeederOutcome> outcomes = new ArrayList<>();
        int inserted = 0;
        int safeSkip = 0;
        int halted = 0;

        for (SyntheticEntityFactory.ProjectTreeData tree : trees) {
            String workCode = tree.getProject().getWorkCode();
            log.info("Seeding project tree for work_code: {}", workCode);

            ProjectTreeSeederService.SeederOutcome outcome;
            try {
                // Important: delegated through Spring-injected proxy bean
                outcome = projectTreeSeederService.seedProjectTree(tree);
            } catch (Exception e) {
                log.error("Unhandled persistence exception while seeding project {}: {}", workCode, e.getMessage(), e);
                outcome = new ProjectTreeSeederService.SeederOutcome(
                        ProjectTreeSeederService.Status.HALTED,
                        workCode,
                        "Database persistence exception: " + e.getMessage()
                );
            }
            outcomes.add(outcome);
            log.info("{}", outcome);

            switch (outcome.getStatus()) {
                case INSERTED:
                    inserted++;
                    break;
                case SAFE_SKIP:
                    safeSkip++;
                    break;
                case HALTED:
                    halted++;
                    if ("STOP_ON_FIRST_FAILURE".equalsIgnoreCase(failurePolicy)) {
                        log.error("STOP_ON_FIRST_FAILURE policy triggered by project {}. Halting orchestration immediately.", workCode);
                        long duration = System.currentTimeMillis() - startTime;
                        return new SeedingReport(duration, trees.size(), inserted, safeSkip, halted, outcomes);
                    }
                    break;
            }
        }

        long duration = System.currentTimeMillis() - startTime;
        SeedingReport report = new SeedingReport(duration, trees.size(), inserted, safeSkip, halted, outcomes);
        log.info("Database seeding orchestration completed. Summary: {}", report);
        return report;
    }
}
