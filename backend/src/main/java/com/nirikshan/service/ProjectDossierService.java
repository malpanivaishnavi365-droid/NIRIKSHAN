package com.nirikshan.service;

import com.nirikshan.client.dto.HistoricalAssessmentResponse;
import com.nirikshan.dto.*;
import com.nirikshan.entity.*;
import com.nirikshan.exception.ProjectNotFoundException;
import com.nirikshan.mapper.AssessmentResponseMapper;
import com.nirikshan.mapper.ProjectDossierMapper;
import com.nirikshan.repository.*;
import com.nirikshan.security.ProjectSecurityService;
import com.nirikshan.security.ProjectSecurityService.UserGeographicScope;
import jakarta.persistence.criteria.Predicate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Service providing read-only project dossier aggregation, paginated listing,
 * contractor profiles, and analytics summaries with strict geographical authorization.
 */
@Service
public class ProjectDossierService {

    private static final Logger log = LoggerFactory.getLogger(ProjectDossierService.class);

    private final ProjectRepository projectRepository;
    private final SanctionOrderRepository sanctionOrderRepository;
    private final MeasurementBookRepository measurementBookRepository;
    private final MbEntryRepository mbEntryRepository;
    private final MilestoneBillRepository milestoneBillRepository;
    private final BillItemRepository billItemRepository;
    private final BillMbItemMappingRepository billMbItemMappingRepository;
    private final PaymentVoucherRepository paymentVoucherRepository;
    private final WorkOrderRepository workOrderRepository;
    private final ContractorRecordRepository contractorRecordRepository;
    private final ContractorPerformanceObservationRepository contractorObservationRepository;
    private final FieldInspectionReportRepository fieldInspectionReportRepository;
    private final ProjectPhotoRepository projectPhotoRepository;
    private final EvidenceRecordRepository evidenceRecordRepository;
    private final ProjectRiskAssessmentRepository assessmentRepository;
    private final ProjectSecurityService securityService;
    private final ProjectDossierMapper dossierMapper;
    private final AssessmentResponseMapper assessmentResponseMapper;

    public ProjectDossierService(
            ProjectRepository projectRepository,
            SanctionOrderRepository sanctionOrderRepository,
            MeasurementBookRepository measurementBookRepository,
            MbEntryRepository mbEntryRepository,
            MilestoneBillRepository milestoneBillRepository,
            BillItemRepository billItemRepository,
            BillMbItemMappingRepository billMbItemMappingRepository,
            PaymentVoucherRepository paymentVoucherRepository,
            WorkOrderRepository workOrderRepository,
            ContractorRecordRepository contractorRecordRepository,
            ContractorPerformanceObservationRepository contractorObservationRepository,
            FieldInspectionReportRepository fieldInspectionReportRepository,
            ProjectPhotoRepository projectPhotoRepository,
            EvidenceRecordRepository evidenceRecordRepository,
            ProjectRiskAssessmentRepository assessmentRepository,
            ProjectSecurityService securityService,
            ProjectDossierMapper dossierMapper,
            AssessmentResponseMapper assessmentResponseMapper) {
        this.projectRepository = projectRepository;
        this.sanctionOrderRepository = sanctionOrderRepository;
        this.measurementBookRepository = measurementBookRepository;
        this.mbEntryRepository = mbEntryRepository;
        this.milestoneBillRepository = milestoneBillRepository;
        this.billItemRepository = billItemRepository;
        this.billMbItemMappingRepository = billMbItemMappingRepository;
        this.paymentVoucherRepository = paymentVoucherRepository;
        this.workOrderRepository = workOrderRepository;
        this.contractorRecordRepository = contractorRecordRepository;
        this.contractorObservationRepository = contractorObservationRepository;
        this.fieldInspectionReportRepository = fieldInspectionReportRepository;
        this.projectPhotoRepository = projectPhotoRepository;
        this.evidenceRecordRepository = evidenceRecordRepository;
        this.assessmentRepository = assessmentRepository;
        this.securityService = securityService;
        this.dossierMapper = dossierMapper;
        this.assessmentResponseMapper = assessmentResponseMapper;
    }

    /**
     * Lists projects with search, filtering, and pagination, strictly constrained to the caller's geographical jurisdiction.
     */
    @Transactional(readOnly = true)
    public ProjectPageResponse<ProjectSummaryDto> listProjects(
            int page,
            int size,
            String search,
            String requestedDistrict,
            String requestedState,
            String status,
            String workCategory,
            String priorityLevel,
            Authentication authentication) {

        UserGeographicScope scope = securityService.resolveCallerScope(authentication);
        if (!scope.isAuthorized()) {
            throw new AccessDeniedException("Caller possesses no authorized role or geographical entitlement");
        }

        // Apply fail-closed geographical boundary constraints based on caller's role claims
        String effectiveState = scope.isNationwide() ? requestedState : scope.state();
        String effectiveDistrict = scope.district() != null ? scope.district() : requestedDistrict;

        // If a non-nationwide caller attempts to query outside their state/district, enforce fail-closed
        if (!scope.isNationwide() && requestedState != null && !requestedState.isBlank()) {
            if (!requestedState.trim().equalsIgnoreCase(scope.state())) {
                throw new AccessDeniedException("Access denied: requested state outside authorized jurisdiction");
            }
        }
        if (scope.district() != null && requestedDistrict != null && !requestedDistrict.isBlank()) {
            if (!requestedDistrict.trim().equalsIgnoreCase(scope.district())) {
                throw new AccessDeniedException("Access denied: requested district outside authorized jurisdiction");
            }
        }

        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100),
                Sort.by(Sort.Direction.DESC, "createdAt", "id"));

        Specification<Project> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (effectiveState != null && !effectiveState.isBlank()) {
                predicates.add(cb.equal(cb.lower(root.get("state")), effectiveState.trim().toLowerCase()));
            }
            if (effectiveDistrict != null && !effectiveDistrict.isBlank()) {
                predicates.add(cb.equal(cb.lower(root.get("district")), effectiveDistrict.trim().toLowerCase()));
            }
            if (status != null && !status.isBlank()) {
                predicates.add(cb.equal(cb.upper(root.get("status")), status.trim().toUpperCase()));
            }
            if (workCategory != null && !workCategory.isBlank()) {
                predicates.add(cb.equal(cb.upper(root.get("workCategory")), workCategory.trim().toUpperCase()));
            }
            if (search != null && !search.isBlank()) {
                String term = "%" + search.trim().toLowerCase() + "%";
                Predicate codeMatch = cb.like(cb.lower(root.get("workCode")), term);
                Predicate titleMatch = cb.like(cb.lower(root.get("title")), term);
                predicates.add(cb.or(codeMatch, titleMatch));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<Project> projectPage = projectRepository.findAll(spec, pageable);
        List<Project> projects = projectPage.getContent();

        if (projects.isEmpty()) {
            return new ProjectPageResponse<>(Collections.emptyList(), page, size, projectPage.getTotalElements(), projectPage.getTotalPages(), projectPage.isFirst(), projectPage.isLast());
        }

        // Bulk-fetch latest assessments for all projects on this page to prevent 1+N queries
        List<UUID> projectIds = projects.stream().map(Project::getId).filter(Objects::nonNull).toList();
        List<ProjectRiskAssessment> assessments = assessmentRepository.findByProjectIdInOrderByAssessmentTimestampDescIdDesc(projectIds);

        Map<UUID, ProjectRiskAssessment> latestByProject = new HashMap<>();
        for (ProjectRiskAssessment pra : assessments) {
            UUID pId = pra.getProject() != null ? pra.getProject().getId() : null;
            if (pId != null && !latestByProject.containsKey(pId)) {
                latestByProject.put(pId, pra);
            }
        }

        List<ProjectSummaryDto> summaryDtos = projects.stream()
                .map(p -> dossierMapper.toSummaryDto(p, latestByProject.get(p.getId())))
                .filter(dto -> {
                    if (priorityLevel == null || priorityLevel.isBlank()) {
                        return true;
                    }
                    String expectedLevel = priorityLevel.trim().toUpperCase();
                    if (dto.latestAssessment() == null) {
                        return "NOT_EVALUATED".equals(expectedLevel) || "UNKNOWN".equals(expectedLevel);
                    }
                    return expectedLevel.equalsIgnoreCase(dto.latestAssessment().priorityLevel());
                })
                .collect(Collectors.toList());

        return new ProjectPageResponse<>(
                summaryDtos,
                page,
                size,
                projectPage.getTotalElements(),
                projectPage.getTotalPages(),
                projectPage.isFirst(),
                projectPage.isLast()
        );
    }

    /**
     * Retrieves the single project master summary.
     */
    @Transactional(readOnly = true)
    public ProjectMasterDto getProjectMaster(UUID projectId, Authentication authentication) {
        verifyAccess(projectId, authentication);
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ProjectNotFoundException(projectId));
        return dossierMapper.toMasterDto(project);
    }

    /**
     * Retrieves the complete, aggregate project dossier.
     */
    @Transactional(readOnly = true)
    public ProjectDossierDto getProjectDossier(UUID projectId, Authentication authentication) {
        verifyAccess(projectId, authentication);

        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ProjectNotFoundException(projectId));

        ProjectMasterDto master = dossierMapper.toMasterDto(project);
        ProjectFinancialsDto financials = getProjectFinancials(projectId, authentication);
        List<MeasurementBookDto> mbs = getProjectMeasurementBooks(projectId, authentication);
        List<WorkOrderDto> workOrders = getProjectWorkOrders(projectId, authentication);
        List<FieldInspectionDto> inspections = getProjectInspections(projectId, authentication);
        ProjectEvidenceDto evidence = getProjectEvidence(projectId, authentication);

        HistoricalAssessmentResponse latestAssessment = assessmentRepository
                .findTopByProjectIdOrderByAssessmentTimestampDescIdDesc(projectId)
                .map(pra -> assessmentResponseMapper.toResponse(pra, projectId))
                .orElse(null);

        return new ProjectDossierDto(
                master,
                financials,
                mbs,
                workOrders,
                inspections,
                evidence,
                latestAssessment
        );
    }

    /**
     * Retrieves financial records, sanction orders, milestone bills, bill items, and payment vouchers.
     */
    @Transactional(readOnly = true)
    public ProjectFinancialsDto getProjectFinancials(UUID projectId, Authentication authentication) {
        verifyAccess(projectId, authentication);

        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ProjectNotFoundException(projectId));

        List<SanctionOrder> sanctionOrders = sanctionOrderRepository.findByProjectId(projectId);
        List<SanctionOrderDto> sanctionDtos = sanctionOrders.stream()
                .map(dossierMapper::toSanctionOrderDto)
                .collect(Collectors.toList());

        List<MilestoneBill> bills = milestoneBillRepository.findByProjectId(projectId);
        List<UUID> billIds = bills.stream().map(MilestoneBill::getId).filter(Objects::nonNull).toList();

        List<BillItem> billItems = new ArrayList<>();
        List<PaymentVoucher> vouchers = new ArrayList<>();
        for (UUID bId : billIds) {
            billItems.addAll(billItemRepository.findByBillId(bId));
            vouchers.addAll(paymentVoucherRepository.findByBillId(bId));
        }

        List<UUID> itemIds = billItems.stream().map(BillItem::getId).filter(Objects::nonNull).toList();
        List<BillMbItemMapping> mappings = new ArrayList<>();
        for (UUID itemId : itemIds) {
            mappings.addAll(billMbItemMappingRepository.findByBillItemId(itemId));
        }

        List<MilestoneBillDto> billDtos = bills.stream()
                .map(b -> dossierMapper.toMilestoneBillDto(b, billItems, mappings))
                .collect(Collectors.toList());

        List<PaymentVoucherDto> voucherDtos = vouchers.stream()
                .map(dossierMapper::toPaymentVoucherDto)
                .collect(Collectors.toList());

        return new ProjectFinancialsDto(
                project.getEstimatedCost(),
                project.getSanctionedAmount(),
                project.getCumulativeExpenditure(),
                project.getReportedPhysicalProgressPct(),
                sanctionDtos,
                billDtos,
                voucherDtos
        );
    }

    /**
     * Retrieves measurement books and entries for a project.
     */
    @Transactional(readOnly = true)
    public List<MeasurementBookDto> getProjectMeasurementBooks(UUID projectId, Authentication authentication) {
        verifyAccess(projectId, authentication);

        List<MeasurementBook> mbs = measurementBookRepository.findByProjectId(projectId);
        if (mbs.isEmpty()) {
            return Collections.emptyList();
        }

        List<UUID> mbIds = mbs.stream().map(MeasurementBook::getId).filter(Objects::nonNull).toList();
        List<MbEntry> entries = mbEntryRepository.findByMeasurementBookIdIn(mbIds);

        return mbs.stream()
                .map(mb -> dossierMapper.toMeasurementBookDto(mb, entries))
                .collect(Collectors.toList());
    }

    /**
     * Retrieves milestone bills and items for a project.
     */
    @Transactional(readOnly = true)
    public List<MilestoneBillDto> getProjectBills(UUID projectId, Authentication authentication) {
        verifyAccess(projectId, authentication);

        List<MilestoneBill> bills = milestoneBillRepository.findByProjectId(projectId);
        if (bills.isEmpty()) {
            return Collections.emptyList();
        }

        List<UUID> billIds = bills.stream().map(MilestoneBill::getId).filter(Objects::nonNull).toList();
        List<BillItem> items = new ArrayList<>();
        for (UUID bId : billIds) {
            items.addAll(billItemRepository.findByBillId(bId));
        }

        List<UUID> itemIds = items.stream().map(BillItem::getId).filter(Objects::nonNull).toList();
        List<BillMbItemMapping> mappings = new ArrayList<>();
        for (UUID itemId : itemIds) {
            mappings.addAll(billMbItemMappingRepository.findByBillItemId(itemId));
        }

        return bills.stream()
                .map(b -> dossierMapper.toMilestoneBillDto(b, items, mappings))
                .collect(Collectors.toList());
    }

    /**
     * Retrieves work orders and contractor information for a project.
     */
    @Transactional(readOnly = true)
    public List<WorkOrderDto> getProjectWorkOrders(UUID projectId, Authentication authentication) {
        verifyAccess(projectId, authentication);

        List<WorkOrder> workOrders = workOrderRepository.findByProjectId(projectId);
        return workOrders.stream()
                .map(dossierMapper::toWorkOrderDto)
                .collect(Collectors.toList());
    }

    /**
     * Retrieves field inspection reports for a project.
     */
    @Transactional(readOnly = true)
    public List<FieldInspectionDto> getProjectInspections(UUID projectId, Authentication authentication) {
        verifyAccess(projectId, authentication);

        List<FieldInspectionReport> reports = fieldInspectionReportRepository.findByProjectIdOrderByInspectionDateDesc(projectId);
        return reports.stream()
                .map(dossierMapper::toFieldInspectionDto)
                .collect(Collectors.toList());
    }

    /**
     * Retrieves photographic evidence and evidence records for a project.
     */
    @Transactional(readOnly = true)
    public ProjectEvidenceDto getProjectEvidence(UUID projectId, Authentication authentication) {
        verifyAccess(projectId, authentication);

        List<ProjectPhoto> photos = projectPhotoRepository.findByProjectId(projectId);
        List<EvidenceRecord> records = evidenceRecordRepository.findByProjectId(projectId);

        List<PhotoEvidenceDto> photoDtos = photos.stream()
                .map(dossierMapper::toPhotoEvidenceDto)
                .collect(Collectors.toList());

        List<EvidenceRecordDto> recordDtos = records.stream()
                .map(dossierMapper::toEvidenceRecordDto)
                .collect(Collectors.toList());

        return new ProjectEvidenceDto(photoDtos, recordDtos);
    }

    /**
     * Retrieves detailed contractor record, active projects count, and performance observations
     * strictly scoped to the caller's authorized geographical jurisdiction.
     */
    @Transactional(readOnly = true)
    public ContractorDetailDto getContractorDetail(UUID contractorId, Authentication authentication) {
        if (contractorId == null) {
            throw new IllegalArgumentException("Contractor identifier must not be null");
        }

        UserGeographicScope scope = securityService.resolveCallerScope(authentication);
        if (!scope.isAuthorized()) {
            throw new AccessDeniedException("Access denied: caller does not possess authorized jurisdiction for contractor details");
        }

        ContractorRecord contractor = contractorRecordRepository.findById(contractorId)
                .orElseThrow(() -> new IllegalArgumentException("Contractor not found with id: " + contractorId));

        List<WorkOrder> workOrders;
        List<ContractorPerformanceObservation> observations;

        if (scope.isNationwide()) {
            workOrders = workOrderRepository.findByContractorIdWithProject(contractorId);
            observations = contractorObservationRepository.findByContractorIdWithProject(contractorId);
        } else if (scope.district() != null) {
            workOrders = workOrderRepository.findByContractorIdAndDistrictAndState(contractorId, scope.district(), scope.state());
            observations = contractorObservationRepository.findByContractorIdAndDistrictAndState(contractorId, scope.district(), scope.state());
        } else {
            workOrders = workOrderRepository.findByContractorIdAndState(contractorId, scope.state());
            observations = contractorObservationRepository.findByContractorIdAndState(contractorId, scope.state());
        }

        List<ContractorWorkOrderDto> woDtos = workOrders.stream()
                .map(wo -> {
                    UUID pId = wo.getProject() != null ? wo.getProject().getId() : null;
                    String pCode = wo.getProject() != null ? wo.getProject().getWorkCode() : null;
                    String pTitle = wo.getProject() != null ? wo.getProject().getTitle() : null;
                    return new ContractorWorkOrderDto(
                            wo.getId(),
                            wo.getWorkOrderNumber(),
                            pId,
                            pCode,
                            pTitle,
                            wo.getAwardedAmount(),
                            wo.getIssueDate()
                    );
                })
                .collect(Collectors.toList());

        List<ContractorObservationDto> obsDtos = observations.stream()
                .map(o -> {
                    UUID pId = o.getProject() != null ? o.getProject().getId() : null;
                    return new ContractorObservationDto(
                            o.getId(),
                            pId,
                            o.getObservationType(),
                            o.getDetails(),
                            o.getReportedDelayDays(),
                            o.getRecordedDate(),
                            o.getReportingOfficerRef()
                    );
                })
                .collect(Collectors.toList());

        // Derived statistics must be calculated from authorized records ONLY
        int activeProjects = workOrders.size();

        String agencyName = contractor.getReportingAgency() != null ? contractor.getReportingAgency().getAgencyName() : null;

        return new ContractorDetailDto(
                contractor.getId(),
                contractor.getReportedName(),
                contractor.getRegistrationGrade(),
                agencyName,
                activeProjects,
                woDtos,
                obsDtos
        );
    }

    /**
     * Aggregates portfolio analytics, risk distribution, data completeness, and district breakdowns
     * strictly scoped to the caller's geographical entitlement.
     */
    @Transactional(readOnly = true)
    public AnalyticsSummaryDto getAnalyticsSummary(Authentication authentication) {
        UserGeographicScope scope = securityService.resolveCallerScope(authentication);
        if (!scope.isAuthorized()) {
            throw new AccessDeniedException("Caller possesses no authorized role or geographical entitlement");
        }

        List<Project> allProjects;
        if (scope.isNationwide()) {
            allProjects = projectRepository.findAll();
        } else if (scope.district() != null) {
            allProjects = projectRepository.findByDistrictAndState(scope.district(), scope.state());
        } else {
            allProjects = projectRepository.findByState(scope.state());
        }

        if (allProjects.isEmpty()) {
            return new AnalyticsSummaryDto(
                    0,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    0.0,
                    Map.of("HIGH", 0L, "MODERATE", 0L, "LOW", 0L, "NOT_EVALUATED", 0L),
                    Map.of("COMPLETE_EVALUATION", 0L, "INSUFFICIENT_EVIDENCE_FIELD_VERIFICATION_RECOMMENDED", 0L),
                    Collections.emptyMap(),
                    Collections.emptyList()
            );
        }

        long totalProjects = allProjects.size();
        BigDecimal totalSanctioned = BigDecimal.ZERO;
        BigDecimal totalExpenditure = BigDecimal.ZERO;
        double sumProgress = 0.0;
        int progressCount = 0;

        Map<String, Long> categoryDist = new HashMap<>();

        for (Project p : allProjects) {
            if (p.getSanctionedAmount() != null) {
                totalSanctioned = totalSanctioned.add(p.getSanctionedAmount());
            }
            if (p.getCumulativeExpenditure() != null) {
                totalExpenditure = totalExpenditure.add(p.getCumulativeExpenditure());
            }
            if (p.getReportedPhysicalProgressPct() != null) {
                sumProgress += p.getReportedPhysicalProgressPct().doubleValue();
                progressCount++;
            }
            String cat = p.getWorkCategory() != null ? p.getWorkCategory() : "OTHER";
            categoryDist.put(cat, categoryDist.getOrDefault(cat, 0L) + 1);
        }

        Double avgProgress = progressCount > 0 ? (sumProgress / progressCount) : 0.0;

        // Fetch latest assessment for each project
        List<UUID> pIds = allProjects.stream().map(Project::getId).filter(Objects::nonNull).toList();
        List<ProjectRiskAssessment> assessments = assessmentRepository.findByProjectIdInOrderByAssessmentTimestampDescIdDesc(pIds);

        Map<UUID, ProjectRiskAssessment> latestByProject = new HashMap<>();
        for (ProjectRiskAssessment pra : assessments) {
            UUID pId = pra.getProject() != null ? pra.getProject().getId() : null;
            if (pId != null && !latestByProject.containsKey(pId)) {
                latestByProject.put(pId, pra);
            }
        }

        Map<String, Long> riskDist = new LinkedHashMap<>();
        riskDist.put("CRITICAL", 0L);
        riskDist.put("HIGH", 0L);
        riskDist.put("MODERATE", 0L);
        riskDist.put("LOW", 0L);
        riskDist.put("NOT_EVALUATED", 0L);

        Map<String, Long> compDist = new LinkedHashMap<>();
        compDist.put("COMPLETE_EVALUATION", 0L);
        compDist.put("INSUFFICIENT_EVIDENCE_FIELD_VERIFICATION_RECOMMENDED", 0L);

        // Group by district for district-level breakdown
        Map<String, List<Project>> byDistrict = allProjects.stream()
                .collect(Collectors.groupingBy(p -> (p.getDistrict() != null ? p.getDistrict() : "Unknown") + "|" + (p.getState() != null ? p.getState() : "Unknown")));

        List<DistrictAnalyticsDto> districtList = new ArrayList<>();

        for (Map.Entry<String, List<Project>> entry : byDistrict.entrySet()) {
            String[] parts = entry.getKey().split("\\|");
            String distName = parts[0];
            String stateName = parts.length > 1 ? parts[1] : "";
            List<Project> distProjects = entry.getValue();

            long distHigh = 0;
            long distMod = 0;
            long distLow = 0;
            long distUnassessed = 0;
            double sumDci = 0.0;
            int dciCount = 0;
            BigDecimal distSanctioned = BigDecimal.ZERO;
            BigDecimal distSpent = BigDecimal.ZERO;

            for (Project p : distProjects) {
                if (p.getSanctionedAmount() != null) distSanctioned = distSanctioned.add(p.getSanctionedAmount());
                if (p.getCumulativeExpenditure() != null) distSpent = distSpent.add(p.getCumulativeExpenditure());

                ProjectRiskAssessment pra = latestByProject.get(p.getId());
                if (pra == null) {
                    distUnassessed++;
                    riskDist.put("NOT_EVALUATED", riskDist.get("NOT_EVALUATED") + 1);
                } else {
                    String level = pra.getPriorityLevel() != null ? pra.getPriorityLevel().toUpperCase() : "NOT_EVALUATED";
                    riskDist.put(level, riskDist.getOrDefault(level, 0L) + 1);

                    String comp = pra.getCompletenessStatus() != null ? pra.getCompletenessStatus() : "INSUFFICIENT_EVIDENCE_FIELD_VERIFICATION_RECOMMENDED";
                    compDist.put(comp, compDist.getOrDefault(comp, 0L) + 1);

                    if ("HIGH".equalsIgnoreCase(level) || "CRITICAL".equalsIgnoreCase(level)) distHigh++;
                    else if ("MODERATE".equalsIgnoreCase(level)) distMod++;
                    else distLow++;

                    if (pra.getDataCompletenessIndex() != null) {
                        sumDci += pra.getDataCompletenessIndex().doubleValue();
                        dciCount++;
                    }
                }
            }

            Double avgDci = dciCount > 0 ? (sumDci / dciCount) : 0.0;

            districtList.add(new DistrictAnalyticsDto(
                    distName,
                    stateName,
                    distProjects.size(),
                    distSanctioned,
                    distSpent,
                    distHigh,
                    distMod,
                    distLow,
                    distUnassessed,
                    BigDecimal.valueOf(avgDci).setScale(3, RoundingMode.HALF_UP).doubleValue()
            ));
        }

        districtList.sort(Comparator.comparing(DistrictAnalyticsDto::highRiskCount).reversed()
                .thenComparing(DistrictAnalyticsDto::totalProjects, Comparator.reverseOrder()));

        return new AnalyticsSummaryDto(
                totalProjects,
                totalSanctioned,
                totalExpenditure,
                BigDecimal.valueOf(avgProgress).setScale(2, RoundingMode.HALF_UP).doubleValue(),
                riskDist,
                compDist,
                categoryDist,
                districtList
        );
    }

    private void verifyAccess(UUID projectId, Authentication authentication) {
        if (!securityService.canAccessProject(authentication, projectId)) {
            throw new AccessDeniedException("Access denied: Project " + projectId + " is outside authorized geographical jurisdiction");
        }
    }
}
