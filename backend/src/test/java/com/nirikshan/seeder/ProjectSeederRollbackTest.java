package com.nirikshan.seeder;

import com.nirikshan.entity.*;
import com.nirikshan.repository.ProjectRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.PrecisionModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verification test proving transactional rollback on simulated failure during project-tree persistence.
 *
 * Invokes the Spring-managed ProjectTreeSeederService proxy to verify that mid-tree persistence
 * failures trigger an immediate rollback (REQUIRES_NEW) leaving zero orphaned partial records.
 *
 * Configured for execution against PostgreSQL 16 with PostGIS.
 * Note: Must not be executed in Checkpoint 4 until live database container is authorized and running.
 */
@SpringBootTest
@ActiveProfiles("test")
class ProjectSeederRollbackTest {

    private static final GeometryFactory GEOMETRY_FACTORY = new GeometryFactory(new PrecisionModel(), 4326);

    @Autowired
    private ProjectTreeSeederService projectTreeSeederService;

    @Autowired
    private ProjectRepository projectRepository;

    @Test
    @DisplayName("Verify mid-tree transaction rollback leaves no partial project record")
    void testProjectTreeTransactionRollback() {
        String testWorkCode = "ROLLBACK-TEST-" + UUID.randomUUID().toString().substring(0, 8);

        UUID projectId = UUID.randomUUID();
        UUID constituencyId = UUID.randomUUID();
        UUID mpId = UUID.randomUUID();
        UUID daId = UUID.randomUUID();
        UUID iaId = UUID.randomUUID();
        UUID contractorId = UUID.randomUUID();

        Constituency constituency = new Constituency(constituencyId, "Test-Constituency", "State", "LOK_SABHA");
        MP mp = new MP(mpId, "Test MP", "LOK_SABHA", LocalDate.now(), "Nodal");
        mp.setConstituency(constituency);
        DistrictAuthority da = new DistrictAuthority(daId, "Test District", "State", "DISTRICT_MAGISTRATE", null);
        ImplementingAgency ia = new ImplementingAgency(iaId, "Test Agency", "PWD", "District", "State");
        ContractorRecord contractor = new ContractorRecord(contractorId, "Test Contractor", ia, "CLASS_A");

        Point point = GEOMETRY_FACTORY.createPoint(new Coordinate(82.0, 25.0));
        point.setSRID(4326);

        Project project = new Project(projectId, testWorkCode, "Test Rollback Project", "ROADS",
                constituency, mp, point, "District", "State",
                BigDecimal.valueOf(100000), BigDecimal.valueOf(100000), LocalDate.now());

        SyntheticEntityFactory.ProjectTreeData tree = new SyntheticEntityFactory.ProjectTreeData(
                project, constituency, mp, da, ia, contractor);

        // Inject an invalid MB entry that intentionally violates database constraints
        // (null normalized_item_description on a persistent MbEntry will throw exception during MB persistence)
        MeasurementBook mb = new MeasurementBook(UUID.randomUUID(), project, "MB-ROLLBACK-01");
        MbEntry faultyEntry = new MbEntry();
        faultyEntry.setId(UUID.randomUUID());
        faultyEntry.setMeasurementBook(mb);
        faultyEntry.setFolioPageNumber("P-01");
        faultyEntry.setEntryDate(LocalDate.now());
        // normalizedItemDescription is null, which violates NOT NULL constraint
        faultyEntry.setNormalizedItemDescription(null);
        faultyEntry.setNumberOfUnits(BigDecimal.ONE);
        faultyEntry.setTotalQuantity(BigDecimal.TEN);
        faultyEntry.setUnitOfMeasure("cum");
        faultyEntry.setClaimedRate(BigDecimal.valueOf(100));
        faultyEntry.setTotalAmount(BigDecimal.valueOf(1000));
        mb.addEntry(faultyEntry);
        tree.getMeasurementBooks().add(mb);

        // When seeding fails mid-tree, the transaction must roll back
        assertThrows(Exception.class, () -> {
            projectTreeSeederService.seedProjectTree(tree);
        }, "Mid-tree failure must propagate and trigger transaction rollback");

        // Verify that the project was rolled back and is NOT present in the database
        Optional<Project> postRollback = projectRepository.findByWorkCode(testWorkCode);
        assertFalse(postRollback.isPresent(), "Project must have been rolled back completely with zero orphaned records");
    }
}
