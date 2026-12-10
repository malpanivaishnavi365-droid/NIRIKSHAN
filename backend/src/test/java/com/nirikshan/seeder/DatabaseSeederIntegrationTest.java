package com.nirikshan.seeder;

import com.nirikshan.entity.EvidenceRecord;
import com.nirikshan.entity.Project;
import com.nirikshan.entity.ProjectPhoto;
import com.nirikshan.repository.ProjectRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration test verifying synthetic fixture parsing, entity hydration,
 * database seeding orchestration, and non-destructive idempotency.
 *
 * Configured for execution against PostgreSQL 16 with PostGIS.
 * Note: Must not be executed in Checkpoint 4 until live database container is authorized and running.
 */
@SpringBootTest
@ActiveProfiles("test")
class DatabaseSeederIntegrationTest {

    @Autowired
    private SyntheticEntityFactory entityFactory;

    @Autowired
    private DatabaseSeederOrchestrator seederOrchestrator;

    @Autowired
    private ProjectTreeSeederService projectTreeSeederService;

    @Autowired
    private ProjectRepository projectRepository;

    private Path getFixturesDir() {
        return seederOrchestrator.resolveFixturesDirectory();
    }

    @Test
    @DisplayName("Verify fixture parsing constructs 5 valid project trees and preserves real photographic metadata")
    void testFixtureParsingAndEntityConstruction() throws Exception {
        Path fixturesDir = getFixturesDir();
        List<SyntheticEntityFactory.ProjectTreeData> trees = entityFactory.loadProjectTrees(fixturesDir);

        assertNotNull(trees, "Project trees must not be null");
        assertEquals(5, trees.size(), "Expected exactly 5 synthetic project trees from fixtures");

        for (SyntheticEntityFactory.ProjectTreeData tree : trees) {
            Project project = tree.getProject();
            assertNotNull(project.getId(), "Project ID must be present");
            assertNotNull(project.getWorkCode(), "Project workCode must be present");
            assertNotNull(project.getLocationGeom(), "Project location geometry must be present");
            assertEquals(4326, project.getLocationGeom().getSRID(), "Geometry SRID must be 4326");

            // Verify child aggregates
            assertFalse(tree.getRecommendations().isEmpty(), "Project must have recommendation");
            assertFalse(tree.getMeasurementBooks().isEmpty(), "Project must have measurement book");
            assertFalse(tree.getMbEntries().isEmpty(), "Project must have MB entries");
            assertFalse(tree.getMilestoneBills().isEmpty(), "Project must have milestone bill");
            assertFalse(tree.getBillItems().isEmpty(), "Milestone bill must have bill items");
            assertFalse(tree.getBillMbItemMappings().isEmpty(), "Must have allocation-aware bill-mb mappings");
            assertFalse(tree.getProjectPhotos().isEmpty(), "Project must have photo evidence");
            assertFalse(tree.getFieldInspectionReports().isEmpty(), "Project must have field inspection report");

            // Verify preservation of real photographic evidence metadata
            for (ProjectPhoto photo : tree.getProjectPhotos()) {
                assertNotNull(photo.getPerceptualHash(), "Real pHash must be preserved from fixture metadata");
                assertNotNull(photo.getExifCaptureTimestamp(), "Real capture timestamp must be preserved from fixture");
                assertNotNull(photo.getExifLatitude(), "Real EXIF latitude must be preserved");
                assertNotNull(photo.getExifLongitude(), "Real EXIF longitude must be preserved");
                assertNotNull(photo.getClaimedConstructionStage(), "Real claimed stage must be preserved");
                assertNotEquals("IN_PROGRESS", photo.getClaimedConstructionStage(), "Claimed stage must not be defaulted to project status");

                // Verify no fabricated fields
                assertNull(photo.getCameraModelSanitized(), "Camera model must not be fabricated");
                assertNull(photo.getMetadataConsistencyScore(), "Metadata consistency score must not be fabricated");
                assertNull(photo.getStageClassificationScore(), "Stage classification score must not be fabricated");
            }

            // Verify evidence records metadata preservation
            for (EvidenceRecord er : tree.getEvidenceRecords()) {
                assertNotNull(er.getIngestionTimestamp(), "Ingestion timestamp must be preserved from fixture");
                if ("PHOTO".equals(er.getEvidenceType())) {
                    assertNotNull(er.getMetadata(), "JSONB metadata must be preserved on photographic evidence records");
                }
            }
        }
    }

    @Test
    @DisplayName("Verify full database seeding and subsequent idempotent content-verified safe-skip")
    void testSeedingAndIdempotentSafeSkip() throws Exception {
        Path fixturesDir = getFixturesDir();

        // First run: Inserts projects
        DatabaseSeederOrchestrator.SeedingReport firstReport = seederOrchestrator.seedFromDirectory(fixturesDir);
        assertNotNull(firstReport);
        assertEquals(5, firstReport.getTotalProjects());
        assertEquals(0, firstReport.getHaltedCount(), "First seeding run should have zero halted projects");

        for (ProjectTreeSeederService.SeederOutcome outcome : firstReport.getOutcomes()) {
            Optional<Project> saved = projectRepository.findByWorkCode(outcome.getWorkCode());
            assertTrue(saved.isPresent(), "Project must exist in repository: " + outcome.getWorkCode());
        }

        // Second run: Deep tree content verification should SAFE_SKIP with 0 writes
        DatabaseSeederOrchestrator.SeedingReport secondReport = seederOrchestrator.seedFromDirectory(fixturesDir);
        assertNotNull(secondReport);
        assertEquals(5, secondReport.getTotalProjects());
        assertEquals(5, secondReport.getSafeSkipCount(), "All 5 projects should have been safely skipped on second run");
        assertEquals(0, secondReport.getInsertedCount(), "Zero writes on second run");
        assertEquals(0, secondReport.getHaltedCount(), "Zero halts on second run");
    }
}
