package com.nirikshan.service;

import com.nirikshan.client.dto.ProjectAssessmentRequest;
import com.nirikshan.entity.*;
import com.nirikshan.exception.ProjectNotFoundException;
import com.nirikshan.mapper.ProjectAssessmentRequestMapper;
import com.nirikshan.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Dedicated service responsible for reading domain aggregates and mapping them into
 * the strictly typed ProjectAssessmentRequest within an isolated read-only transaction.
 *
 * Guarantees:
 * 1. Read-only transaction boundary: All lazy relationships (contractor, evidenceRecord, project)
 *    are fully traversed and mapped to DTOs while the EntityManager session is open.
 * 2. Complete isolation from HTTP calls: This service returns the fully constructed DTO,
 *    allowing the database transaction and connection to be closed BEFORE calling the AI microservice.
 * 3. Open EntityManager in View independent: Functions correctly with open-in-view: false.
 */
@Service
public class ProjectAssessmentPreparationService {

    private static final Logger log = LoggerFactory.getLogger(ProjectAssessmentPreparationService.class);

    private final ProjectRepository projectRepository;
    private final MeasurementBookRepository measurementBookRepository;
    private final MbEntryRepository mbEntryRepository;
    private final MilestoneBillRepository milestoneBillRepository;
    private final WorkOrderRepository workOrderRepository;
    private final ContractorPerformanceObservationRepository contractorObservationRepository;
    private final ProjectPhotoRepository projectPhotoRepository;
    private final ProjectAssessmentRequestMapper requestMapper;

    @Value("${nirikshan.evidence.historical-photos-limit:0}")
    private int historicalPhotosLimit;

    public ProjectAssessmentPreparationService(
            ProjectRepository projectRepository,
            MeasurementBookRepository measurementBookRepository,
            MbEntryRepository mbEntryRepository,
            MilestoneBillRepository milestoneBillRepository,
            WorkOrderRepository workOrderRepository,
            ContractorPerformanceObservationRepository contractorObservationRepository,
            ProjectPhotoRepository projectPhotoRepository,
            ProjectAssessmentRequestMapper requestMapper) {
        this.projectRepository = projectRepository;
        this.measurementBookRepository = measurementBookRepository;
        this.mbEntryRepository = mbEntryRepository;
        this.milestoneBillRepository = milestoneBillRepository;
        this.workOrderRepository = workOrderRepository;
        this.contractorObservationRepository = contractorObservationRepository;
        this.projectPhotoRepository = projectPhotoRepository;
        this.requestMapper = requestMapper;
    }

    void setHistoricalPhotosLimit(int historicalPhotosLimit) {
        this.historicalPhotosLimit = historicalPhotosLimit;
    }

    /**
     * Loads all required domain entities and completes DTO mapping inside an isolated read-only transaction.
     *
     * @param projectId The project UUID
     * @param triggerType Assessment trigger type (e.g. MANUAL_ASSESSMENT, TRIGGER_BILL)
     * @return Fully constructed PreparedAssessmentContext containing the project and mapped DTO
     */
    @Transactional(readOnly = true)
    public PreparedAssessmentContext prepareAssessment(UUID projectId, String triggerType) {
        if (projectId == null) {
            throw new IllegalArgumentException("Project identifier must not be null");
        }

        log.debug("Preparing assessment request under read-only transaction: projectId={}, triggerType={}",
                projectId, triggerType);

        // 1. Retrieve project master
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ProjectNotFoundException(projectId));

        // 2. Retrieve measurement books and their folios (bulk-fetched in a single query to eliminate 1+N)
        List<MeasurementBook> measurementBooks = measurementBookRepository.findByProjectId(projectId);
        List<MbEntry> mbEntries = new ArrayList<>();
        if (measurementBooks != null && !measurementBooks.isEmpty()) {
            List<UUID> mbIds = measurementBooks.stream()
                    .map(MeasurementBook::getId)
                    .filter(Objects::nonNull)
                    .toList();
            if (!mbIds.isEmpty()) {
                List<MbEntry> entries = mbEntryRepository.findByMeasurementBookIdIn(mbIds);
                if (entries != null) {
                    mbEntries.addAll(entries);
                }
            }
        }

        // 3. Retrieve milestone bills
        List<MilestoneBill> bills = milestoneBillRepository.findByProjectId(projectId);

        // 4. Retrieve work orders and contractor record (eagerly fetched via @EntityGraph)
        List<WorkOrder> workOrders = workOrderRepository.findByProjectId(projectId);
        WorkOrder primaryWorkOrder = (workOrders != null && !workOrders.isEmpty()) ? workOrders.get(0) : null;
        ContractorRecord contractor = primaryWorkOrder != null ? primaryWorkOrder.getContractor() : null;

        List<ContractorPerformanceObservation> contractorObservations = Collections.emptyList();
        if (contractor != null && contractor.getId() != null) {
            List<ContractorPerformanceObservation> obs = contractorObservationRepository.findByContractorId(contractor.getId());
            if (obs != null) {
                contractorObservations = obs;
            }
        }

        // 5. Retrieve project photos (eagerly fetched via @EntityGraph with evidenceRecord)
        List<ProjectPhoto> photos = projectPhotoRepository.findByProjectId(projectId);

        // 6. Retrieve potential duplicate candidates (same district and state, excluding current project)
        List<Project> candidateProjects = Collections.emptyList();
        if (project.getDistrict() != null && project.getState() != null) {
            List<Project> districtProjects = projectRepository.findByDistrictAndState(project.getDistrict(), project.getState());
            if (districtProjects != null) {
                candidateProjects = districtProjects.stream()
                        .filter(p -> p.getId() != null && !p.getId().equals(projectId))
                        .collect(Collectors.toList());
            }
        }

        // 7. Retrieve historical photos for pHash collision checks (excluding current project, non-null pHash, project eagerly loaded)
        List<ProjectPhoto> historicalPhotos;
        if (historicalPhotosLimit > 0) {
            Pageable pageable = PageRequest.of(0, historicalPhotosLimit, Sort.by(Sort.Direction.DESC, "createdAt", "id"));
            historicalPhotos = projectPhotoRepository.findByPerceptualHashIsNotNullAndProjectIdNot(projectId, pageable);
        } else {
            historicalPhotos = projectPhotoRepository.findByPerceptualHashIsNotNullAndProjectIdNot(projectId);
        }
        if (historicalPhotos == null) {
            historicalPhotos = Collections.emptyList();
        }

        // 8. Map to strictly typed ProjectAssessmentRequest while session is active
        ProjectAssessmentRequest request = requestMapper.mapToRequest(
                project,
                measurementBooks,
                mbEntries,
                bills,
                primaryWorkOrder,
                contractor,
                contractorObservations,
                photos,
                historicalPhotos,
                candidateProjects,
                triggerType
        );

        return new PreparedAssessmentContext(project, request);
    }
}
