package com.nirikshan.seeder;

import com.nirikshan.entity.*;
import com.nirikshan.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

/**
 * Transactional service executing the non-destructive idempotency contract for individual project trees.
 *
 * Each project is processed in an isolated transaction (REQUIRES_NEW) so that previously committed
 * project trees remain committed even if a subsequent project tree fails or halts.
 */
@Service
public class ProjectTreeSeederService {

    private static final Logger log = LoggerFactory.getLogger(ProjectTreeSeederService.class);

    public enum Status {
        INSERTED,
        SAFE_SKIP,
        HALTED
    }

    public static class SeederOutcome {
        private final Status status;
        private final String workCode;
        private final String message;

        public SeederOutcome(Status status, String workCode, String message) {
            this.status = status;
            this.workCode = workCode;
            this.message = message;
        }

        public Status getStatus() { return status; }
        public String getWorkCode() { return workCode; }
        public String getMessage() { return message; }

        @Override
        public String toString() {
            return "[" + status + "] Project " + workCode + ": " + message;
        }
    }

    private final ConstituencyRepository constituencyRepository;
    private final MPRepository mpRepository;
    private final DistrictAuthorityRepository districtAuthorityRepository;
    private final ImplementingAgencyRepository implementingAgencyRepository;
    private final ContractorRecordRepository contractorRecordRepository;
    private final ProjectRepository projectRepository;
    private final WorkOrderRepository workOrderRepository;
    private final EvidenceRecordRepository evidenceRecordRepository;
    private final MeasurementBookRepository measurementBookRepository;
    private final MbEntryRepository mbEntryRepository;
    private final MilestoneBillRepository milestoneBillRepository;
    private final BillItemRepository billItemRepository;
    private final BillMbItemMappingRepository billMbItemMappingRepository;
    private final PaymentVoucherRepository paymentVoucherRepository;
    private final ProjectPhotoRepository projectPhotoRepository;
    private final FieldInspectionReportRepository fieldInspectionReportRepository;

    public ProjectTreeSeederService(
            ConstituencyRepository constituencyRepository,
            MPRepository mpRepository,
            DistrictAuthorityRepository districtAuthorityRepository,
            ImplementingAgencyRepository implementingAgencyRepository,
            ContractorRecordRepository contractorRecordRepository,
            ProjectRepository projectRepository,
            WorkOrderRepository workOrderRepository,
            EvidenceRecordRepository evidenceRecordRepository,
            MeasurementBookRepository measurementBookRepository,
            MbEntryRepository mbEntryRepository,
            MilestoneBillRepository milestoneBillRepository,
            BillItemRepository billItemRepository,
            BillMbItemMappingRepository billMbItemMappingRepository,
            PaymentVoucherRepository paymentVoucherRepository,
            ProjectPhotoRepository projectPhotoRepository,
            FieldInspectionReportRepository fieldInspectionReportRepository) {
        this.constituencyRepository = constituencyRepository;
        this.mpRepository = mpRepository;
        this.districtAuthorityRepository = districtAuthorityRepository;
        this.implementingAgencyRepository = implementingAgencyRepository;
        this.contractorRecordRepository = contractorRecordRepository;
        this.projectRepository = projectRepository;
        this.workOrderRepository = workOrderRepository;
        this.evidenceRecordRepository = evidenceRecordRepository;
        this.measurementBookRepository = measurementBookRepository;
        this.mbEntryRepository = mbEntryRepository;
        this.milestoneBillRepository = milestoneBillRepository;
        this.billItemRepository = billItemRepository;
        this.billMbItemMappingRepository = billMbItemMappingRepository;
        this.paymentVoucherRepository = paymentVoucherRepository;
        this.projectPhotoRepository = projectPhotoRepository;
        this.fieldInspectionReportRepository = fieldInspectionReportRepository;
    }

    /**
     * Seeds or verifies a single project tree within an isolated transactional boundary.
     *
     * @param tree the project tree data bundle
     * @return SeederOutcome indicating INSERTED, SAFE_SKIP, or HALTED
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public SeederOutcome seedProjectTree(SyntheticEntityFactory.ProjectTreeData tree) {
        Project project = tree.getProject();
        String workCode = project.getWorkCode();

        Optional<Project> existingOpt = projectRepository.findByWorkCode(workCode);
        if (existingOpt.isPresent()) {
            Project existing = existingOpt.get();
            log.info("Project with work_code {} already exists (ID: {}). Performing deep tree verification...", workCode, existing.getId());
            return performDeepTreeVerification(existing, tree);
        }

        // Validate billing allocations before executing any database writes
        String allocationValidationError = validateBillingAllocations(tree);
        if (allocationValidationError != null) {
            log.error("Allocation validation failed for project {}: {}", workCode, allocationValidationError);
            return new SeederOutcome(Status.HALTED, workCode, "Billing allocation validation failure: " + allocationValidationError);
        }

        log.info("Persisting complete new project tree for work_code: {}", workCode);
        persistProjectTree(tree);

        return new SeederOutcome(Status.INSERTED, workCode, "Successfully persisted complete project tree.");
    }

    private SeederOutcome performDeepTreeVerification(Project existing, SyntheticEntityFactory.ProjectTreeData tree) {
        String workCode = existing.getWorkCode();
        UUID existingId = existing.getId();

        // 1. Verify Project core attributes
        Project expProject = tree.getProject();
        if (!Objects.equals(existing.getStatus(), expProject.getStatus())) {
            return halt(workCode, String.format("Project status mismatch: existing '%s' vs expected '%s'", existing.getStatus(), expProject.getStatus()));
        }
        if (!Objects.equals(existing.getTitle(), expProject.getTitle())) {
            return halt(workCode, String.format("Project title mismatch: existing '%s' vs expected '%s'", existing.getTitle(), expProject.getTitle()));
        }
        if (existing.getEstimatedCost() == null || expProject.getEstimatedCost() == null
                || existing.getEstimatedCost().compareTo(expProject.getEstimatedCost()) != 0) {
            return halt(workCode, String.format("Project estimatedCost mismatch: existing %s vs expected %s", existing.getEstimatedCost(), expProject.getEstimatedCost()));
        }
        if (existing.getSanctionedAmount() == null || expProject.getSanctionedAmount() == null
                || existing.getSanctionedAmount().compareTo(expProject.getSanctionedAmount()) != 0) {
            return halt(workCode, String.format("Project sanctionedAmount mismatch: existing %s vs expected %s", existing.getSanctionedAmount(), expProject.getSanctionedAmount()));
        }
        if (expProject.getCumulativeExpenditure() != null && existing.getCumulativeExpenditure() != null
                && existing.getCumulativeExpenditure().compareTo(expProject.getCumulativeExpenditure()) != 0) {
            return halt(workCode, String.format("Project cumulativeExpenditure mismatch: existing %s vs expected %s", existing.getCumulativeExpenditure(), expProject.getCumulativeExpenditure()));
        }

        // 2. Verify Measurement Books and MB Entries
        List<MeasurementBook> existingMbs = measurementBookRepository.findByProjectId(existingId);
        List<MeasurementBook> expMbs = tree.getMeasurementBooks();
        if (existingMbs.size() != expMbs.size()) {
            return halt(workCode, String.format("Measurement book count mismatch: found %d vs expected %d", existingMbs.size(), expMbs.size()));
        }
        Map<String, MeasurementBook> existingMbByNum = new HashMap<>();
        for (MeasurementBook mb : existingMbs) {
            existingMbByNum.put(mb.getMbNumber(), mb);
        }
        for (MeasurementBook expMb : expMbs) {
            MeasurementBook existMb = existingMbByNum.get(expMb.getMbNumber());
            if (existMb == null) {
                return halt(workCode, String.format("Missing expected MB number: %s", expMb.getMbNumber()));
            }
            if (!Objects.equals(existMb.getStatus(), expMb.getStatus())) {
                return halt(workCode, String.format("MB %s status mismatch: existing '%s' vs expected '%s'", expMb.getMbNumber(), existMb.getStatus(), expMb.getStatus()));
            }
            if (!Objects.equals(existMb.getCustodianJeRef(), expMb.getCustodianJeRef())) {
                return halt(workCode, String.format("MB %s custodianJeRef mismatch: existing '%s' vs expected '%s'", expMb.getMbNumber(), existMb.getCustodianJeRef(), expMb.getCustodianJeRef()));
            }

            // Verify MB entries for this MB
            List<MbEntry> existEntries = mbEntryRepository.findByMeasurementBookId(existMb.getId());
            List<MbEntry> expEntries = new ArrayList<>();
            for (MbEntry e : tree.getMbEntries()) {
                if (e.getMeasurementBook().getMbNumber().equals(expMb.getMbNumber())) {
                    expEntries.add(e);
                }
            }
            if (existEntries.size() != expEntries.size()) {
                return halt(workCode, String.format("MB %s entry count mismatch: found %d vs expected %d", expMb.getMbNumber(), existEntries.size(), expEntries.size()));
            }
            Map<String, MbEntry> existEntriesByFolio = new HashMap<>();
            for (MbEntry ee : existEntries) {
                existEntriesByFolio.put(ee.getFolioPageNumber(), ee);
            }
            for (MbEntry expEntry : expEntries) {
                MbEntry matchEntry = existEntriesByFolio.get(expEntry.getFolioPageNumber());
                if (matchEntry == null) {
                    return halt(workCode, String.format("MB %s missing entry for folio page: %s", expMb.getMbNumber(), expEntry.getFolioPageNumber()));
                }
                if (matchEntry.getTotalQuantity().compareTo(expEntry.getTotalQuantity()) != 0) {
                    return halt(workCode, String.format("MB %s entry %s totalQuantity mismatch: existing %s vs expected %s",
                            expMb.getMbNumber(), expEntry.getFolioPageNumber(), matchEntry.getTotalQuantity(), expEntry.getTotalQuantity()));
                }
                if (matchEntry.getClaimedRate().compareTo(expEntry.getClaimedRate()) != 0) {
                    return halt(workCode, String.format("MB %s entry %s claimedRate mismatch: existing %s vs expected %s",
                            expMb.getMbNumber(), expEntry.getFolioPageNumber(), matchEntry.getClaimedRate(), expEntry.getClaimedRate()));
                }
                if (matchEntry.getTotalAmount().compareTo(expEntry.getTotalAmount()) != 0) {
                    return halt(workCode, String.format("MB %s entry %s totalAmount mismatch: existing %s vs expected %s",
                            expMb.getMbNumber(), expEntry.getFolioPageNumber(), matchEntry.getTotalAmount(), expEntry.getTotalAmount()));
                }
                if (!Objects.equals(matchEntry.getNormalizedItemDescription(), expEntry.getNormalizedItemDescription())) {
                    return halt(workCode, String.format("MB %s entry %s description mismatch", expMb.getMbNumber(), expEntry.getFolioPageNumber()));
                }
            }
        }

        // 3. Verify Milestone Bills, Bill Items & Mappings
        List<MilestoneBill> existingBills = milestoneBillRepository.findByProjectId(existingId);
        List<MilestoneBill> expBills = tree.getMilestoneBills();
        if (existingBills.size() != expBills.size()) {
            return halt(workCode, String.format("Milestone bill count mismatch: found %d vs expected %d", existingBills.size(), expBills.size()));
        }
        Map<String, MilestoneBill> existBillByNum = new HashMap<>();
        for (MilestoneBill b : existingBills) {
            existBillByNum.put(b.getBillNumber(), b);
        }
        for (MilestoneBill expBill : expBills) {
            MilestoneBill existBill = existBillByNum.get(expBill.getBillNumber());
            if (existBill == null) {
                return halt(workCode, String.format("Missing expected bill with number: %s", expBill.getBillNumber()));
            }
            if (existBill.getClaimedAmount().compareTo(expBill.getClaimedAmount()) != 0) {
                return halt(workCode, String.format("Bill %s claimedAmount mismatch: existing %s vs expected %s", expBill.getBillNumber(), existBill.getClaimedAmount(), expBill.getClaimedAmount()));
            }
            if (existBill.getPassedAmount().compareTo(expBill.getPassedAmount()) != 0) {
                return halt(workCode, String.format("Bill %s passedAmount mismatch: existing %s vs expected %s", expBill.getBillNumber(), existBill.getPassedAmount(), expBill.getPassedAmount()));
            }
            if (!Objects.equals(existBill.getStatus(), expBill.getStatus())) {
                return halt(workCode, String.format("Bill %s status mismatch: existing '%s' vs expected '%s'", expBill.getBillNumber(), existBill.getStatus(), expBill.getStatus()));
            }

            // Verify Bill Items
            List<BillItem> existItems = billItemRepository.findByBillId(existBill.getId());
            existItems.sort(Comparator.comparingInt(BillItem::getItemSequence));
            List<BillItem> expItems = new ArrayList<>(expBill.getBillItems());
            expItems.sort(Comparator.comparingInt(BillItem::getItemSequence));
            if (existItems.size() != expItems.size()) {
                return halt(workCode, String.format("Bill %s item count mismatch: found %d vs expected %d", expBill.getBillNumber(), existItems.size(), expItems.size()));
            }
            for (int i = 0; i < expItems.size(); i++) {
                BillItem expItem = expItems.get(i);
                BillItem matchItem = existItems.get(i);
                if (matchItem.getItemSequence() != expItem.getItemSequence()) {
                    return halt(workCode, String.format("Bill %s item sequence mismatch: %d vs %d", expBill.getBillNumber(), matchItem.getItemSequence(), expItem.getItemSequence()));
                }
                if (matchItem.getClaimedAmount().compareTo(expItem.getClaimedAmount()) != 0) {
                    return halt(workCode, String.format("Bill %s item %d claimedAmount mismatch", expBill.getBillNumber(), matchItem.getItemSequence()));
                }

                // Verify BillMbItemMappings for this BillItem
                List<BillMbItemMapping> existMappings = billMbItemMappingRepository.findByBillItemId(matchItem.getId());
                List<BillMbItemMapping> expMappings = new ArrayList<>();
                for (BillMbItemMapping m : tree.getBillMbItemMappings()) {
                    if (m.getBillItem().getId().equals(expItem.getId())) {
                        expMappings.add(m);
                    }
                }
                if (existMappings.size() != expMappings.size()) {
                    return halt(workCode, String.format("Bill %s item %d mapping count mismatch: found %d vs expected %d",
                            expBill.getBillNumber(), matchItem.getItemSequence(), existMappings.size(), expMappings.size()));
                }
                for (BillMbItemMapping expM : expMappings) {
                    boolean foundMapping = false;
                    for (BillMbItemMapping existM : existMappings) {
                        if (existM.getContributingQuantity().compareTo(expM.getContributingQuantity()) == 0
                                && existM.getContributingAmount().compareTo(expM.getContributingAmount()) == 0) {
                            foundMapping = true;
                            break;
                        }
                    }
                    if (!foundMapping) {
                        return halt(workCode, String.format("Bill %s item %d missing matching MB allocation mapping (quantity: %s, amount: %s)",
                                expBill.getBillNumber(), matchItem.getItemSequence(), expM.getContributingQuantity(), expM.getContributingAmount()));
                    }
                }
            }
        }

        // 4. Verify Evidence Records and Project Photos
        List<EvidenceRecord> existEvs = evidenceRecordRepository.findByProjectId(existingId);
        List<EvidenceRecord> expEvs = tree.getEvidenceRecords();
        if (existEvs.size() != expEvs.size()) {
            return halt(workCode, String.format("Evidence record count mismatch: found %d vs expected %d", existEvs.size(), expEvs.size()));
        }
        List<ProjectPhoto> existPhotos = projectPhotoRepository.findByProjectId(existingId);
        List<ProjectPhoto> expPhotos = tree.getProjectPhotos();
        if (existPhotos.size() != expPhotos.size()) {
            return halt(workCode, String.format("Project photo count mismatch: found %d vs expected %d", existPhotos.size(), expPhotos.size()));
        }
        for (ProjectPhoto expPhoto : expPhotos) {
            boolean photoMatched = false;
            for (ProjectPhoto existP : existPhotos) {
                if (Objects.equals(existP.getClaimedConstructionStage(), expPhoto.getClaimedConstructionStage())
                        && Objects.equals(existP.getPerceptualHash(), expPhoto.getPerceptualHash())) {
                    photoMatched = true;
                    break;
                }
            }
            if (!photoMatched) {
                return halt(workCode, String.format("Missing matching project photo for stage '%s' with pHash '%s'",
                        expPhoto.getClaimedConstructionStage(), expPhoto.getPerceptualHash()));
            }
        }

        // 5. Verify Field Inspection Reports
        List<FieldInspectionReport> existFirs = fieldInspectionReportRepository.findByProjectIdOrderByInspectionDateDesc(existingId);
        List<FieldInspectionReport> expFirs = tree.getFieldInspectionReports();
        if (existFirs.size() != expFirs.size()) {
            return halt(workCode, String.format("Field inspection report count mismatch: found %d vs expected %d", existFirs.size(), expFirs.size()));
        }
        for (FieldInspectionReport expFir : expFirs) {
            boolean firMatched = false;
            for (FieldInspectionReport existFir : existFirs) {
                if (Objects.equals(existFir.getInspectionDate(), expFir.getInspectionDate())
                        && Objects.equals(existFir.getInspectingOfficerRef(), expFir.getInspectingOfficerRef())
                        && Objects.equals(existFir.getObservedPhysicalStage(), expFir.getObservedPhysicalStage())
                        && Objects.equals(existFir.getMeasurementVerificationStatus(), expFir.getMeasurementVerificationStatus())
                        && Objects.equals(existFir.getDisposition(), expFir.getDisposition())) {
                    firMatched = true;
                    break;
                }
            }
            if (!firMatched) {
                return halt(workCode, String.format("Missing matching field inspection report for date %s by %s",
                        expFir.getInspectionDate(), expFir.getInspectingOfficerRef()));
            }
        }

        log.info("Deep tree content verification passed for {}. Record contents, attributes, and relationships matched. SAFE_SKIP with 0 writes.", workCode);
        return new SeederOutcome(Status.SAFE_SKIP, workCode, "Existing tree matched deep content verification criteria perfectly. Skipped with 0 writes.");
    }

    private SeederOutcome halt(String workCode, String msg) {
        log.warn("Deep verification halted for {}: {}", workCode, msg);
        return new SeederOutcome(Status.HALTED, workCode, msg);
    }

    private void persistProjectTree(SyntheticEntityFactory.ProjectTreeData tree) {
        // 1. Ensure master administrative records exist
        Constituency constituency = tree.getConstituency();
        if (!constituencyRepository.existsById(constituency.getId())) {
            constituencyRepository.save(constituency);
        }

        MP mp = tree.getMp();
        if (!mpRepository.existsById(mp.getId())) {
            mpRepository.save(mp);
        }

        DistrictAuthority da = tree.getDistrictAuthority();
        if (!districtAuthorityRepository.existsById(da.getId())) {
            districtAuthorityRepository.save(da);
        }

        ImplementingAgency ia = tree.getImplementingAgency();
        if (!implementingAgencyRepository.existsById(ia.getId())) {
            implementingAgencyRepository.save(ia);
        }

        // 2. Ensure contractor record exists
        ContractorRecord contractor = tree.getContractorRecord();
        if (!contractorRecordRepository.existsById(contractor.getId())) {
            contractorRecordRepository.save(contractor);
        }

        // 3. Persist Project (cascades Recommendation and SanctionOrder aggregates)
        Project project = tree.getProject();
        projectRepository.save(project);

        // 4. Persist WorkOrders
        for (WorkOrder wo : tree.getWorkOrders()) {
            workOrderRepository.save(wo);
        }

        // 5. Persist EvidenceRecords
        for (EvidenceRecord er : tree.getEvidenceRecords()) {
            evidenceRecordRepository.save(er);
        }

        // 6. Persist MeasurementBooks and MbEntries
        for (MeasurementBook mb : tree.getMeasurementBooks()) {
            measurementBookRepository.save(mb);
            for (MbEntry entry : mb.getEntries()) {
                mbEntryRepository.save(entry);
            }
        }

        // 7. Persist MilestoneBills and BillItems
        for (MilestoneBill bill : tree.getMilestoneBills()) {
            milestoneBillRepository.save(bill);
            for (BillItem item : bill.getBillItems()) {
                billItemRepository.save(item);
            }

            // Persist PaymentVouchers
            for (PaymentVoucher pv : bill.getPaymentVouchers()) {
                paymentVoucherRepository.save(pv);
            }
        }

        // 8. Persist BillMbItemMappings
        for (BillMbItemMapping mapping : tree.getBillMbItemMappings()) {
            billMbItemMappingRepository.save(mapping);
        }

        // 9. Persist ProjectPhotos
        for (ProjectPhoto photo : tree.getProjectPhotos()) {
            projectPhotoRepository.save(photo);
        }

        // 10. Persist FieldInspectionReports
        for (FieldInspectionReport fir : tree.getFieldInspectionReports()) {
            fieldInspectionReportRepository.save(fir);
        }
    }

    /**
     * Safeguard: Validates billing allocation totals against claimed quantities and MB entries.
     *
     * Application Policy: Total billed quantity allocated against an MB entry cannot exceed its measured totalQuantity.
     */
    private String validateBillingAllocations(SyntheticEntityFactory.ProjectTreeData tree) {
        Map<UUID, BigDecimal> totalAllocatedPerMbEntry = new HashMap<>();

        for (BillMbItemMapping mapping : tree.getBillMbItemMappings()) {
            MbEntry entry = mapping.getMbEntry();
            BillItem item = mapping.getBillItem();

            if (entry == null || item == null) {
                return "Mapping references null MbEntry or BillItem";
            }

            BigDecimal contribQty = mapping.getContributingQuantity();
            if (contribQty == null || contribQty.compareTo(BigDecimal.ZERO) <= 0) {
                return "Non-positive contributing quantity: " + contribQty;
            }

            BigDecimal currentTotal = totalAllocatedPerMbEntry.getOrDefault(entry.getId(), BigDecimal.ZERO);
            BigDecimal newTotal = currentTotal.add(contribQty);
            totalAllocatedPerMbEntry.put(entry.getId(), newTotal);

            // Check against entry's measured quantity
            if (newTotal.compareTo(entry.getTotalQuantity()) > 0) {
                return String.format("Cumulative allocated quantity (%s) exceeds MB entry total measured quantity (%s) for entry %s",
                        newTotal, entry.getTotalQuantity(), entry.getId());
            }
        }

        return null; // Valid
    }
}
