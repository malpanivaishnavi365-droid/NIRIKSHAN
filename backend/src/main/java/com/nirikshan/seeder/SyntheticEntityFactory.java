package com.nirikshan.seeder;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.nirikshan.entity.*;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.PrecisionModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.*;

/**
 * Factory responsible for parsing synthetic JSON fixtures and constructing fully-hydrated,
 * valid JPA entity trees with proper bidirectional relationships and PostGIS geometries.
 *
 * Adheres strictly to frozen Slice 1 fixture structures and does not invent database columns.
 */
@Component
public class SyntheticEntityFactory {

    private static final Logger log = LoggerFactory.getLogger(SyntheticEntityFactory.class);
    private static final GeometryFactory GEOMETRY_FACTORY = new GeometryFactory(new PrecisionModel(), 4326);

    private final ObjectMapper objectMapper;

    public SyntheticEntityFactory() {
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
    }

    /**
     * Container holding a project entity alongside all related domain records in its tree.
     */
    public static class ProjectTreeData {
        private final Project project;
        private final Constituency constituency;
        private final MP mp;
        private final DistrictAuthority districtAuthority;
        private final ImplementingAgency implementingAgency;
        private final ContractorRecord contractorRecord;
        private final List<Recommendation> recommendations = new ArrayList<>();
        private final List<SanctionOrder> sanctionOrders = new ArrayList<>();
        private final List<WorkOrder> workOrders = new ArrayList<>();
        private final List<EvidenceRecord> evidenceRecords = new ArrayList<>();
        private final List<MeasurementBook> measurementBooks = new ArrayList<>();
        private final List<MbEntry> mbEntries = new ArrayList<>();
        private final List<MilestoneBill> milestoneBills = new ArrayList<>();
        private final List<BillItem> billItems = new ArrayList<>();
        private final List<BillMbItemMapping> billMbItemMappings = new ArrayList<>();
        private final List<PaymentVoucher> paymentVouchers = new ArrayList<>();
        private final List<ProjectPhoto> projectPhotos = new ArrayList<>();
        private final List<FieldInspectionReport> fieldInspectionReports = new ArrayList<>();

        public ProjectTreeData(Project project, Constituency constituency, MP mp,
                               DistrictAuthority districtAuthority, ImplementingAgency implementingAgency,
                               ContractorRecord contractorRecord) {
            this.project = project;
            this.constituency = constituency;
            this.mp = mp;
            this.districtAuthority = districtAuthority;
            this.implementingAgency = implementingAgency;
            this.contractorRecord = contractorRecord;
        }

        public Project getProject() { return project; }
        public Constituency getConstituency() { return constituency; }
        public MP getMp() { return mp; }
        public DistrictAuthority getDistrictAuthority() { return districtAuthority; }
        public ImplementingAgency getImplementingAgency() { return implementingAgency; }
        public ContractorRecord getContractorRecord() { return contractorRecord; }
        public List<Recommendation> getRecommendations() { return recommendations; }
        public List<SanctionOrder> getSanctionOrders() { return sanctionOrders; }
        public List<WorkOrder> getWorkOrders() { return workOrders; }
        public List<EvidenceRecord> getEvidenceRecords() { return evidenceRecords; }
        public List<MeasurementBook> getMeasurementBooks() { return measurementBooks; }
        public List<MbEntry> getMbEntries() { return mbEntries; }
        public List<MilestoneBill> getMilestoneBills() { return milestoneBills; }
        public List<BillItem> getBillItems() { return billItems; }
        public List<BillMbItemMapping> getBillMbItemMappings() { return billMbItemMappings; }
        public List<PaymentVoucher> getPaymentVouchers() { return paymentVouchers; }
        public List<ProjectPhoto> getProjectPhotos() { return projectPhotos; }
        public List<FieldInspectionReport> getFieldInspectionReports() { return fieldInspectionReports; }
    }

    /**
     * Parses all synthetic fixture files from the given directory and builds ProjectTreeData bundles.
     *
     * @param fixturesDir directory containing synthetic fixture JSON files
     * @return List of fully-hydrated ProjectTreeData structures
     * @throws IOException if fixture reading or parsing fails
     */
    public List<ProjectTreeData> loadProjectTrees(Path fixturesDir) throws IOException {
        log.info("Loading synthetic fixture datasets from directory: {}", fixturesDir.toAbsolutePath());

        JsonNode projectsArray = readJsonArray(fixturesDir.resolve("projects.json"));
        JsonNode evidenceArray = readJsonArray(fixturesDir.resolve("evidence_records.json"));
        JsonNode mbArray = readJsonArray(fixturesDir.resolve("measurement_books.json"));
        JsonNode mbEntriesArray = readJsonArray(fixturesDir.resolve("mb_entries.json"));
        JsonNode billsArray = readJsonArray(fixturesDir.resolve("bills.json"));
        JsonNode mappingsArray = readJsonArray(fixturesDir.resolve("bill_mb_item_mappings.json"));
        JsonNode inspectionsArray = readJsonArray(fixturesDir.resolve("field_inspection_reports.json"));

        // Index evidence records by ID, ProjectId, and extract raw metadata
        Map<UUID, EvidenceRecord> evidenceById = new HashMap<>();
        Map<UUID, List<EvidenceRecord>> evidenceByProjectId = new HashMap<>();
        Map<UUID, JsonNode> evidenceMetadataById = new HashMap<>();
        parseEvidenceRecords(evidenceArray, evidenceById, evidenceByProjectId, evidenceMetadataById);

        // Index MBs by ID and by ProjectId
        Map<UUID, MeasurementBook> mbById = new HashMap<>();
        Map<UUID, List<MeasurementBook>> mbByProjectId = new HashMap<>();
        parseMeasurementBooks(mbArray, evidenceById, mbById, mbByProjectId);

        // Index MB entries by ID and by MB ID
        Map<UUID, MbEntry> mbEntryById = new HashMap<>();
        Map<UUID, List<MbEntry>> mbEntriesByMbId = new HashMap<>();
        parseMbEntries(mbEntriesArray, mbById, mbEntryById, mbEntriesByMbId);

        // Index Bills and BillItems
        Map<UUID, MilestoneBill> billById = new HashMap<>();
        Map<UUID, List<MilestoneBill>> billsByProjectId = new HashMap<>();
        Map<UUID, BillItem> billItemById = new HashMap<>();
        parseBills(billsArray, evidenceById, billById, billsByProjectId, billItemById);

        // Index BillMbItemMappings
        Map<UUID, List<BillMbItemMapping>> mappingsByBillId = new HashMap<>();
        parseMappings(mappingsArray, billItemById, mbEntryById, mappingsByBillId);

        // Index FieldInspectionReports
        Map<UUID, List<FieldInspectionReport>> inspectionsByProjectId = new HashMap<>();
        parseInspections(inspectionsArray, inspectionsByProjectId);

        // Build ProjectTreeData for each project
        List<ProjectTreeData> projectTrees = new ArrayList<>();
        for (JsonNode pNode : projectsArray) {
            UUID projectId = UUID.fromString(pNode.get("id").asText());
            String workCode = pNode.get("workCode").asText();
            String title = pNode.get("title").asText();
            String description = pNode.hasNonNull("description") ? pNode.get("description").asText() : null;
            String workCategory = pNode.get("workCategory").asText();

            UUID constituencyId = UUID.fromString(pNode.get("constituencyId").asText());
            UUID mpId = UUID.fromString(pNode.get("mpId").asText());
            UUID daId = UUID.fromString(pNode.get("districtAuthorityId").asText());
            UUID iaId = UUID.fromString(pNode.get("implementingAgencyId").asText());
            UUID contractorId = UUID.fromString(pNode.get("contractorId").asText());

            JsonNode locNode = pNode.get("location");
            double lat = locNode.get("latitude").asDouble();
            double lon = locNode.get("longitude").asDouble();
            String locPrecision = locNode.hasNonNull("locationPrecision") ? locNode.get("locationPrecision").asText() : "EXACT_GPS";
            String villageTown = locNode.hasNonNull("villageTown") ? locNode.get("villageTown").asText() : null;
            String blockTehsil = locNode.hasNonNull("blockTehsil") ? locNode.get("blockTehsil").asText() : null;
            String district = locNode.get("district").asText();
            String state = locNode.get("state").asText();

            Point pointGeom = GEOMETRY_FACTORY.createPoint(new Coordinate(lon, lat));
            pointGeom.setSRID(4326);

            JsonNode finNode = pNode.get("financials");
            BigDecimal estCost = finNode.get("estimatedCost").decimalValue();
            BigDecimal sancAmt = finNode.get("sanctionedAmount").decimalValue();
            BigDecimal cumExp = finNode.hasNonNull("cumulativeExpenditure")
                    ? finNode.get("cumulativeExpenditure").decimalValue()
                    : BigDecimal.ZERO;

            JsonNode dateNode = pNode.get("dates");
            LocalDate recDate = LocalDate.parse(dateNode.get("recommendedDate").asText());
            LocalDate sancDate = dateNode.hasNonNull("sanctionDate") ? LocalDate.parse(dateNode.get("sanctionDate").asText()) : null;
            LocalDate woDate = dateNode.hasNonNull("workOrderDate") ? LocalDate.parse(dateNode.get("workOrderDate").asText()) : null;
            LocalDate stipDate = dateNode.hasNonNull("stipulatedCompletionDate") ? LocalDate.parse(dateNode.get("stipulatedCompletionDate").asText()) : null;
            LocalDate actDate = dateNode.hasNonNull("actualCompletionDate") ? LocalDate.parse(dateNode.get("actualCompletionDate").asText()) : null;

            BigDecimal progressPct = pNode.hasNonNull("reportedPhysicalProgressPct")
                    ? pNode.get("reportedPhysicalProgressPct").decimalValue()
                    : BigDecimal.ZERO;
            String status = pNode.get("status").asText();

            // Construct deterministic master records for this project's administrative linkages
            Constituency constituency = new Constituency(constituencyId, "Constituency-" + district, state, "LOK_SABHA");
            MP mp = new MP(mpId, "Member of Parliament (" + district + ")", "LOK_SABHA", recDate, district);
            mp.setConstituency(constituency);

            DistrictAuthority da = new DistrictAuthority(daId, district, state, "DISTRICT_MAGISTRATE", null);

            ImplementingAgency ia = new ImplementingAgency(iaId, "DRDA / PWD " + district, "PWD", district, state);
            ContractorRecord contractor = new ContractorRecord(contractorId, "Contractor (" + contractorId.toString().substring(0, 8) + ")", ia, "CLASS_A");

            Project project = new Project(projectId, workCode, title, workCategory, constituency, mp, pointGeom, district, state, estCost, sancAmt, recDate);
            project.setDescription(description);
            project.setDistrictAuthority(da);
            project.setImplementingAgency(ia);
            project.setLocationPrecision(locPrecision);
            project.setVillageTown(villageTown);
            project.setBlockTehsil(blockTehsil);
            project.setCumulativeExpenditure(cumExp);
            project.setSanctionDate(sancDate);
            project.setWorkOrderDate(woDate);
            project.setStipulatedCompletionDate(stipDate);
            project.setActualCompletionDate(actDate);
            project.setReportedPhysicalProgressPct(progressPct);
            project.setStatus(status);

            ProjectTreeData tree = new ProjectTreeData(project, constituency, mp, da, ia, contractor);

            // Recommendations & Sanctions
            Recommendation rec = new Recommendation(UUID.randomUUID(), project, mp, sancAmt, recDate);
            rec.setRecommendationLetterRef("REC/" + workCode);
            rec.setPriorityOrder(1);
            project.addRecommendation(rec);
            tree.getRecommendations().add(rec);

            if (sancDate != null) {
                SanctionOrder sanction = new SanctionOrder(UUID.randomUUID(), project, da, "AS/" + workCode, sancDate, "FS/" + workCode, sancDate, sancAmt, 12);
                project.addSanctionOrder(sanction);
                tree.getSanctionOrders().add(sanction);
            }

            // Work Order
            if (woDate != null) {
                LocalDate stipComp = stipDate != null ? stipDate : woDate.plusMonths(12);
                WorkOrder wo = new WorkOrder(UUID.randomUUID(), project, contractor, "WO-" + workCode, sancAmt, woDate, woDate, stipComp);
                tree.getWorkOrders().add(wo);
            }

            // Evidence records
            List<EvidenceRecord> projEv = evidenceByProjectId.getOrDefault(projectId, Collections.emptyList());
            for (EvidenceRecord ev : projEv) {
                ev.setProject(project);
                tree.getEvidenceRecords().add(ev);

                // If evidence is a PHOTO, create associated ProjectPhoto entity from real fixture metadata
                if ("PHOTO".equals(ev.getEvidenceType())) {
                    JsonNode meta = evidenceMetadataById.get(ev.getId());
                    String claimedStage = (meta != null && meta.hasNonNull("claimedStage"))
                            ? meta.get("claimedStage").asText()
                            : "UNKNOWN";
                    Double exifLat = (meta != null && meta.hasNonNull("exifLatitude"))
                            ? meta.get("exifLatitude").asDouble()
                            : null;
                    Double exifLon = (meta != null && meta.hasNonNull("exifLongitude"))
                            ? meta.get("exifLongitude").asDouble()
                            : null;
                    OffsetDateTime captureTs = (meta != null && meta.hasNonNull("captureTimestamp"))
                            ? OffsetDateTime.parse(meta.get("captureTimestamp").asText())
                            : null;
                    String pHash = (meta != null && meta.hasNonNull("pHash"))
                            ? meta.get("pHash").asText()
                            : null;

                    ProjectPhoto photo = new ProjectPhoto(UUID.randomUUID(), ev, project, claimedStage);
                    photo.setExifLatitude(exifLat);
                    photo.setExifLongitude(exifLon);
                    photo.setExifCaptureTimestamp(captureTs);
                    photo.setPerceptualHash(pHash);
                    // Do not invent camera model or unasserted AI/CV scores
                    tree.getProjectPhotos().add(photo);
                }
            }

            // Measurement Books & Entries
            List<MeasurementBook> projMbs = mbByProjectId.getOrDefault(projectId, Collections.emptyList());
            for (MeasurementBook mb : projMbs) {
                mb.setProject(project);
                tree.getMeasurementBooks().add(mb);

                List<MbEntry> entries = mbEntriesByMbId.getOrDefault(mb.getId(), Collections.emptyList());
                for (MbEntry entry : entries) {
                    mb.addEntry(entry);
                    tree.getMbEntries().add(entry);
                }
            }

            // Bills, BillItems & Vouchers
            List<MilestoneBill> projBills = billsByProjectId.getOrDefault(projectId, Collections.emptyList());
            for (MilestoneBill bill : projBills) {
                bill.setProject(project);
                tree.getMilestoneBills().add(bill);

                for (BillItem item : bill.getBillItems()) {
                    tree.getBillItems().add(item);

                    // Attach mappings for this bill item
                    List<BillMbItemMapping> maps = mappingsByBillId.getOrDefault(bill.getId(), Collections.emptyList());
                    for (BillMbItemMapping m : maps) {
                        if (m.getBillItem().getId().equals(item.getId())) {
                            tree.getBillMbItemMappings().add(m);
                        }
                    }
                }

                // Deterministically generate PaymentVoucher for passed bill
                PaymentVoucher voucher = new PaymentVoucher(UUID.randomUUID(), bill, "VCHR-" + bill.getBillNumber(), bill.getPassedAmount(), bill.getSubmissionDate());
                voucher.setPfmsRefNumber("PFMS-TXN-" + bill.getBillNumber());
                bill.getPaymentVouchers().add(voucher);
                tree.getPaymentVouchers().add(voucher);
            }

            // Field Inspection Reports
            List<FieldInspectionReport> projInspections = inspectionsByProjectId.getOrDefault(projectId, Collections.emptyList());
            for (FieldInspectionReport fir : projInspections) {
                fir.setProject(project);
                tree.getFieldInspectionReports().add(fir);
            }

            projectTrees.add(tree);
        }

        log.info("Successfully constructed {} project tree data bundles from fixtures.", projectTrees.size());
        return projectTrees;
    }

    private JsonNode readJsonArray(Path filePath) throws IOException {
        File file = filePath.toFile();
        if (!file.exists()) {
            throw new IOException("Required synthetic fixture file does not exist: " + filePath.toAbsolutePath());
        }
        JsonNode root = objectMapper.readTree(file);
        if (!root.isArray()) {
            throw new IOException("Expected JSON array in fixture: " + filePath.getFileName());
        }
        return root;
    }

    private void parseEvidenceRecords(JsonNode array, Map<UUID, EvidenceRecord> byId,
                                      Map<UUID, List<EvidenceRecord>> byProj,
                                      Map<UUID, JsonNode> rawMetaById) {
        for (JsonNode n : array) {
            UUID id = UUID.fromString(n.get("id").asText());
            UUID projId = UUID.fromString(n.get("projectId").asText());
            String evType = n.get("evidenceType").asText();
            String srcType = n.get("sourceType").asText();
            String docUri = n.get("documentReferenceUri").asText();

            EvidenceRecord er = new EvidenceRecord(id, null, evType, srcType, docUri);
            if (n.hasNonNull("sourceReferenceId")) er.setSourceReferenceId(n.get("sourceReferenceId").asText());
            if (n.hasNonNull("recordDate")) er.setRecordDate(LocalDate.parse(n.get("recordDate").asText()));
            if (n.hasNonNull("ingestionTimestamp")) er.setIngestionTimestamp(OffsetDateTime.parse(n.get("ingestionTimestamp").asText()));
            if (n.hasNonNull("recorderActorRef")) er.setRecorderActorRef(n.get("recorderActorRef").asText());
            if (n.hasNonNull("sha256Hash")) er.setSha256Hash(n.get("sha256Hash").asText());
            if (n.hasNonNull("fileMimeType")) er.setFileMimeType(n.get("fileMimeType").asText());
            if (n.hasNonNull("fileSizeBytes")) er.setFileSizeBytes(n.get("fileSizeBytes").asLong());
            if (n.hasNonNull("verificationStatus")) er.setVerificationStatus(n.get("verificationStatus").asText());
            if (n.hasNonNull("metadata")) {
                er.setMetadata(n.get("metadata").toString());
                rawMetaById.put(id, n.get("metadata"));
            }

            byId.put(id, er);
            byProj.computeIfAbsent(projId, k -> new ArrayList<>()).add(er);
        }
    }

    private void parseMeasurementBooks(JsonNode array, Map<UUID, EvidenceRecord> evById, Map<UUID, MeasurementBook> byId, Map<UUID, List<MeasurementBook>> byProj) {
        for (JsonNode n : array) {
            UUID id = UUID.fromString(n.get("id").asText());
            UUID projId = UUID.fromString(n.get("projectId").asText());
            String mbNum = n.get("mbNumber").asText();

            MeasurementBook mb = new MeasurementBook(id, null, mbNum);
            if (n.hasNonNull("dateOfIssue")) mb.setDateOfIssue(LocalDate.parse(n.get("dateOfIssue").asText()));
            if (n.hasNonNull("custodianJeRef")) mb.setCustodianJeRef(n.get("custodianJeRef").asText());
            if (n.hasNonNull("supervisingAeRef")) mb.setSupervisingAeRef(n.get("supervisingAeRef").asText());
            if (n.hasNonNull("status")) mb.setStatus(n.get("status").asText());
            if (n.hasNonNull("evidenceRecordId")) {
                UUID evId = UUID.fromString(n.get("evidenceRecordId").asText());
                mb.setEvidenceRecord(evById.get(evId));
            }

            byId.put(id, mb);
            byProj.computeIfAbsent(projId, k -> new ArrayList<>()).add(mb);
        }
    }

    private void parseMbEntries(JsonNode array, Map<UUID, MeasurementBook> mbById, Map<UUID, MbEntry> byId, Map<UUID, List<MbEntry>> byMbId) {
        for (JsonNode n : array) {
            UUID id = UUID.fromString(n.get("id").asText());
            UUID mbId = UUID.fromString(n.get("mbId").asText());
            MeasurementBook mb = mbById.get(mbId);

            String folio = n.get("folioPageNumber").asText();
            LocalDate entryDate = LocalDate.parse(n.get("entryDate").asText());
            String desc = n.get("normalizedItemDescription").asText();

            JsonNode mNode = n.get("measurements");
            BigDecimal units = mNode.get("numberOfUnits").decimalValue();
            BigDecimal qty = mNode.get("totalQuantity").decimalValue();
            String uom = mNode.get("unitOfMeasure").asText();

            BigDecimal rate = n.get("claimedRate").decimalValue();
            BigDecimal amt = n.get("totalAmount").decimalValue();

            MbEntry entry = new MbEntry(id, mb, folio, entryDate, desc, units, qty, uom, rate, amt);
            if (n.hasNonNull("itemCode")) entry.setItemCode(n.get("itemCode").asText());
            if (n.hasNonNull("specificationGrade")) entry.setSpecificationGrade(n.get("specificationGrade").asText());
            if (n.hasNonNull("sorEditionYear")) entry.setSorEditionYear(n.get("sorEditionYear").asInt());
            if (n.hasNonNull("region")) entry.setRegion(n.get("region").asText());
            if (n.hasNonNull("signedByJe")) entry.setSignedByJe(n.get("signedByJe").asBoolean());
            if (n.hasNonNull("checkedByAe")) entry.setCheckedByAe(n.get("checkedByAe").asBoolean());

            byId.put(id, entry);
            byMbId.computeIfAbsent(mbId, k -> new ArrayList<>()).add(entry);
        }
    }

    private void parseBills(JsonNode array, Map<UUID, EvidenceRecord> evById, Map<UUID, MilestoneBill> byId, Map<UUID, List<MilestoneBill>> byProj, Map<UUID, BillItem> itemById) {
        for (JsonNode n : array) {
            UUID id = UUID.fromString(n.get("id").asText());
            UUID projId = UUID.fromString(n.get("projectId").asText());
            String billNum = n.get("billNumber").asText();
            String billType = n.get("billType").asText();
            BigDecimal claimed = n.get("claimedAmount").decimalValue();
            BigDecimal passed = n.get("passedAmount").decimalValue();
            BigDecimal pct = n.get("claimedMilestonePct").decimalValue();
            LocalDate subDate = LocalDate.parse(n.get("submissionDate").asText());

            MilestoneBill bill = new MilestoneBill(id, null, billNum, billType, claimed, passed, pct, subDate);
            if (n.hasNonNull("approvalDate")) bill.setApprovalDate(LocalDate.parse(n.get("approvalDate").asText()));
            if (n.hasNonNull("status")) bill.setStatus(n.get("status").asText());
            if (n.hasNonNull("evidenceRecordId")) {
                UUID evId = UUID.fromString(n.get("evidenceRecordId").asText());
                bill.setEvidenceRecord(evById.get(evId));
            }

            if (n.hasNonNull("items") && n.get("items").isArray()) {
                for (JsonNode itemNode : n.get("items")) {
                    UUID itemId = UUID.fromString(itemNode.get("id").asText());
                    int seq = itemNode.get("itemSequence").asInt();
                    String desc = itemNode.get("description").asText();
                    BigDecimal itemQty = itemNode.get("claimedQuantity").decimalValue();
                    BigDecimal itemRate = itemNode.get("rate").decimalValue();
                    BigDecimal itemAmt = itemNode.get("claimedAmount").decimalValue();

                    BillItem item = new BillItem(itemId, bill, seq, desc, itemQty, itemRate, itemAmt);
                    bill.addBillItem(item);
                    itemById.put(itemId, item);
                }
            }

            byId.put(id, bill);
            byProj.computeIfAbsent(projId, k -> new ArrayList<>()).add(bill);
        }
    }

    private void parseMappings(JsonNode array, Map<UUID, BillItem> itemById, Map<UUID, MbEntry> mbEntryById, Map<UUID, List<BillMbItemMapping>> byBillId) {
        for (JsonNode n : array) {
            UUID id = UUID.fromString(n.get("id").asText());
            UUID billId = UUID.fromString(n.get("billId").asText());
            UUID billItemId = UUID.fromString(n.get("billItemId").asText());
            UUID mbEntryId = UUID.fromString(n.get("mbEntryId").asText());

            BillItem billItem = itemById.get(billItemId);
            MbEntry mbEntry = mbEntryById.get(mbEntryId);

            if (billItem == null || mbEntry == null) {
                log.warn("Mapping {} references missing bill item {} or mb entry {}", id, billItemId, mbEntryId);
                continue;
            }

            BigDecimal contribQty = n.get("contributingQuantity").decimalValue();
            BigDecimal contribAmt = n.get("contributingAmount").decimalValue();

            BillMbItemMapping mapping = new BillMbItemMapping(id, billItem, mbEntry, contribQty, contribAmt);
            if (n.hasNonNull("reconciliationNotes")) {
                mapping.setReconciliationNotes(n.get("reconciliationNotes").asText());
            }

            byBillId.computeIfAbsent(billId, k -> new ArrayList<>()).add(mapping);
        }
    }

    private void parseInspections(JsonNode array, Map<UUID, List<FieldInspectionReport>> byProj) {
        for (JsonNode n : array) {
            UUID id = UUID.fromString(n.get("id").asText());
            UUID projId = UUID.fromString(n.get("projectId").asText());
            String officerRef = n.get("inspectingOfficerRef").asText();
            String desig = n.get("officerDesignation").asText();
            LocalDate insDate = LocalDate.parse(n.get("inspectionDate").asText());
            String stage = n.get("observedPhysicalStage").asText();
            String verStatus = n.get("measurementVerificationStatus").asText();
            String remarks = n.get("inspectionRemarks").asText();
            String disp = n.get("disposition").asText();

            FieldInspectionReport fir = new FieldInspectionReport(id, null, officerRef, desig, insDate, stage, verStatus, remarks, disp);
            byProj.computeIfAbsent(projId, k -> new ArrayList<>()).add(fir);
        }
    }
}
