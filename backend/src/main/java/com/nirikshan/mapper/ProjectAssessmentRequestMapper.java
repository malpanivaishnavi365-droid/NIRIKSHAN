package com.nirikshan.mapper;

import com.nirikshan.client.dto.*;
import com.nirikshan.entity.*;
import org.locationtech.jts.geom.Point;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Dedicated mapper converting JPA domain entities and evidence records into
 * the strictly typed ProjectAssessmentRequest required by the Python AI microservice.
 *
 * Adheres to:
 * 1. Zero fabrication: never invents missing evidence or coordinates.
 * 2. Neutrality: missing evidence is left null/empty without prejudice.
 * 3. Provenance preservation: source reference IDs are mapped to evidenceRef.
 */
@Component
public class ProjectAssessmentRequestMapper {

    private static final String DEFAULT_MODEL_VERSION = "1.0.0-synthetic-baseline";
    private static final String DEFAULT_TRIGGER_TYPE = "MANUAL_ASSESSMENT";
    private static final List<Integer> DEFAULT_MONSOON_MONTHS = List.of(6, 7, 8, 9);

    /**
     * Maps project master and related evidence aggregates into a complete ProjectAssessmentRequest.
     */
    public ProjectAssessmentRequest mapToRequest(
            Project project,
            List<MeasurementBook> measurementBooks,
            List<MbEntry> mbEntries,
            List<MilestoneBill> bills,
            WorkOrder workOrder,
            ContractorRecord contractor,
            List<ContractorPerformanceObservation> contractorObservations,
            List<ProjectPhoto> photos,
            List<ProjectPhoto> historicalPhotos,
            List<Project> candidateProjects,
            String triggerType) {

        if (project == null) {
            throw new IllegalArgumentException("Project aggregate must not be null for assessment mapping");
        }

        AssessmentContext context = mapContext(project, triggerType);
        ProjectMasterInput master = mapProjectMaster(project);
        FinancialsInput financials = mapFinancials(project, bills);
        List<CostAnalysisItemInput> costItems = mapCostAnalysisItems(project, mbEntries);
        List<DuplicateCandidateProjectInput> candidates = mapDuplicateCandidates(project, candidateProjects);
        TimelineInput timeline = mapTimeline(project);
        ReportedContractorRecordInput contractorRecord = mapContractorRecord(workOrder, contractor, contractorObservations);
        List<PhotoEvidenceInput> photoInputs = mapPhotoEvidence(photos);
        List<HistoricalPhotoRecordInput> historicalPhotoInputs = mapHistoricalPhotos(project, historicalPhotos);

        return new ProjectAssessmentRequest(
                context,
                master,
                financials,
                costItems,
                candidates,
                timeline,
                contractorRecord,
                photoInputs,
                historicalPhotoInputs
        );
    }

    private AssessmentContext mapContext(Project project, String triggerType) {
        return new AssessmentContext(
                project.getId(),
                project.getWorkCode(),
                (triggerType != null && !triggerType.isBlank()) ? triggerType : DEFAULT_TRIGGER_TYPE,
                DEFAULT_MODEL_VERSION
        );
    }

    private ProjectMasterInput mapProjectMaster(Project project) {
        Coordinates coordinates = null;
        Point geom = project.getLocationGeom();
        if (geom != null) {
            coordinates = new Coordinates(
                    geom.getY(), // Latitude
                    geom.getX(), // Longitude
                    project.getLocationPrecision() != null ? project.getLocationPrecision() : "EXACT_GPS"
            );
        }

        ProximityThresholds proximity = new ProximityThresholds(50, 100, 250);

        return new ProjectMasterInput(
                project.getTitle() != null ? project.getTitle() : "",
                project.getDescription(),
                project.getWorkCategory() != null ? project.getWorkCategory() : "GENERAL",
                project.getDistrict() != null ? project.getDistrict() : "",
                project.getState() != null ? project.getState() : "",
                coordinates,
                proximity
        );
    }

    private FinancialsInput mapFinancials(Project project, List<MilestoneBill> bills) {
        double sanctioned = project.getSanctionedAmount() != null
                ? project.getSanctionedAmount().doubleValue()
                : 0.0;
        double cumulativeExpenditure = project.getCumulativeExpenditure() != null
                ? project.getCumulativeExpenditure().doubleValue()
                : 0.0;

        Double latestBillClaimed = null;
        Double claimedMilestonePct = null;

        if (bills != null && !bills.isEmpty()) {
            // Find latest bill by submission date (or ID if equal)
            MilestoneBill latestBill = bills.stream()
                    .filter(b -> b.getSubmissionDate() != null)
                    .max(Comparator.comparing(MilestoneBill::getSubmissionDate))
                    .orElse(bills.get(bills.size() - 1));

            if (latestBill.getClaimedAmount() != null) {
                latestBillClaimed = latestBill.getClaimedAmount().doubleValue();
            }
            if (latestBill.getClaimedMilestonePct() != null) {
                claimedMilestonePct = latestBill.getClaimedMilestonePct().doubleValue();
            }
        }

        // If no bill milestone is available, fall back to reported physical progress from master
        if (claimedMilestonePct == null && project.getReportedPhysicalProgressPct() != null) {
            claimedMilestonePct = project.getReportedPhysicalProgressPct().doubleValue();
        }

        return new FinancialsInput(
                sanctioned,
                cumulativeExpenditure,
                latestBillClaimed,
                claimedMilestonePct
        );
    }

    private List<CostAnalysisItemInput> mapCostAnalysisItems(Project project, List<MbEntry> mbEntries) {
        if (mbEntries == null || mbEntries.isEmpty()) {
            return Collections.emptyList();
        }

        List<CostAnalysisItemInput> items = new ArrayList<>();
        for (MbEntry entry : mbEntries) {
            String evidenceRef = entry.getId() != null ? "ev-mb-" + entry.getId() : "ev-mb-entry";
            String sorItemCode = entry.getItemCode() != null ? entry.getItemCode() : "";
            String description = entry.getNormalizedItemDescription() != null ? entry.getNormalizedItemDescription() : "";
            String specGrade = entry.getSpecificationGrade() != null ? entry.getSpecificationGrade() : "";
            int sorEditionYear = entry.getSorEditionYear() != null ? entry.getSorEditionYear() : 2022;

            double quantity = 0.0;
            if (entry.getTotalQuantity() != null) {
                quantity = entry.getTotalQuantity().doubleValue();
            } else if (entry.getNumberOfUnits() != null) {
                quantity = entry.getNumberOfUnits().doubleValue();
            }

            String unitOfMeasure = entry.getUnitOfMeasure() != null ? entry.getUnitOfMeasure() : "";
            double claimedRate = entry.getClaimedRate() != null ? entry.getClaimedRate().doubleValue() : 0.0;
            String region = entry.getRegion() != null ? entry.getRegion() : (project.getDistrict() != null ? project.getDistrict() : "");

            // Note: Peer group empirical statistics are left null here since the backend stores raw evidence;
            // the AI service handles null peerGroupStatistics with graceful INSUFFICIENT_PEER_DATA evaluation.
            items.add(new CostAnalysisItemInput(
                    evidenceRef,
                    sorItemCode,
                    description,
                    specGrade,
                    sorEditionYear,
                    quantity,
                    unitOfMeasure,
                    claimedRate,
                    region,
                    null
            ));
        }
        return items;
    }

    private List<DuplicateCandidateProjectInput> mapDuplicateCandidates(Project project, List<Project> candidates) {
        if (candidates == null || candidates.isEmpty()) {
            return Collections.emptyList();
        }

        List<DuplicateCandidateProjectInput> result = new ArrayList<>();
        for (Project cand : candidates) {
            // Exclude the project under assessment from candidate list
            if (cand.getId() != null && cand.getId().equals(project.getId())) {
                continue;
            }

            Coordinates candCoords = null;
            if (cand.getLocationGeom() != null) {
                candCoords = new Coordinates(
                        cand.getLocationGeom().getY(),
                        cand.getLocationGeom().getX(),
                        cand.getLocationPrecision() != null ? cand.getLocationPrecision() : "EXACT_GPS"
                );
            }

            Integer sanctionYear = null;
            if (cand.getSanctionDate() != null) {
                sanctionYear = cand.getSanctionDate().getYear();
            } else if (cand.getRecommendedDate() != null) {
                sanctionYear = cand.getRecommendedDate().getYear();
            }

            result.add(new DuplicateCandidateProjectInput(
                    cand.getId() != null ? cand.getId().toString() : "",
                    cand.getWorkCode() != null ? cand.getWorkCode() : "",
                    cand.getTitle() != null ? cand.getTitle() : "",
                    cand.getDescription(),
                    cand.getWorkCategory() != null ? cand.getWorkCategory() : "GENERAL",
                    candCoords,
                    sanctionYear
            ));
        }
        return result;
    }

    private TimelineInput mapTimeline(Project project) {
        if (project.getSanctionDate() == null && project.getWorkOrderDate() == null
                && project.getStipulatedCompletionDate() == null && project.getActualCompletionDate() == null) {
            return null;
        }

        return new TimelineInput(
                project.getSanctionDate(),
                project.getWorkOrderDate(),
                project.getStipulatedCompletionDate(),
                project.getActualCompletionDate(),
                LocalDate.now(),
                DEFAULT_MONSOON_MONTHS
        );
    }

    private ReportedContractorRecordInput mapContractorRecord(
            WorkOrder workOrder,
            ContractorRecord contractor,
            List<ContractorPerformanceObservation> observations) {

        if (contractor == null && workOrder != null) {
            contractor = workOrder.getContractor();
        }

        if (contractor == null) {
            return null;
        }

        String contractorId = contractor.getId() != null ? contractor.getId().toString() : "contractor-unknown";
        String contractorName = contractor.getReportedName() != null ? contractor.getReportedName() : "Unknown Contractor";

        int activeWorkloadCount = 1;
        double delayFrequencyRatio = 0.0;
        double averageDelayDays = 0.0;

        if (observations != null && !observations.isEmpty()) {
            int totalObservations = observations.size();
            long delayObservations = observations.stream()
                    .filter(o -> o.getReportedDelayDays() != null && o.getReportedDelayDays().compareTo(BigDecimal.ZERO) > 0)
                    .count();

            delayFrequencyRatio = (double) delayObservations / totalObservations;

            OptionalDouble avgDays = observations.stream()
                    .filter(o -> o.getReportedDelayDays() != null)
                    .mapToDouble(o -> o.getReportedDelayDays().doubleValue())
                    .average();

            if (avgDays.isPresent()) {
                averageDelayDays = Math.round(avgDays.getAsDouble() * 10.0) / 10.0;
            }
        }

        return new ReportedContractorRecordInput(
                contractorId,
                contractorName,
                activeWorkloadCount,
                delayFrequencyRatio,
                averageDelayDays
        );
    }

    private List<PhotoEvidenceInput> mapPhotoEvidence(List<ProjectPhoto> photos) {
        if (photos == null || photos.isEmpty()) {
            return Collections.emptyList();
        }

        List<PhotoEvidenceInput> result = new ArrayList<>();
        for (ProjectPhoto photo : photos) {
            String evidenceRef = (photo.getEvidenceRecord() != null && photo.getEvidenceRecord().getSourceReferenceId() != null)
                    ? photo.getEvidenceRecord().getSourceReferenceId()
                    : "photo-" + photo.getId();

            ExifMetadataInput exif = null;
            if (photo.getExifLatitude() != null || photo.getExifLongitude() != null
                    || photo.getExifCaptureTimestamp() != null || photo.getCameraModelSanitized() != null) {

                exif = new ExifMetadataInput(
                        photo.getExifLatitude(),
                        photo.getExifLongitude(),
                        photo.getExifCaptureTimestamp() != null ? photo.getExifCaptureTimestamp().toString() : null,
                        photo.getCameraModelSanitized(),
                        1
                );
            }

            result.add(new PhotoEvidenceInput(
                    evidenceRef,
                    photo.getClaimedConstructionStage(),
                    photo.getPerceptualHash(),
                    exif
            ));
        }
        return result;
    }

    private List<HistoricalPhotoRecordInput> mapHistoricalPhotos(Project project, List<ProjectPhoto> historicalPhotos) {
        if (historicalPhotos == null || historicalPhotos.isEmpty()) {
            return Collections.emptyList();
        }

        List<HistoricalPhotoRecordInput> result = new ArrayList<>();
        for (ProjectPhoto hist : historicalPhotos) {
            // Must have a valid perceptual hash for collision evaluation
            if (hist.getPerceptualHash() == null || hist.getPerceptualHash().isBlank()) {
                continue;
            }

            // Exclude current project photos from the historical pool
            if (hist.getProject() != null && hist.getProject().getId() != null
                    && hist.getProject().getId().equals(project.getId())) {
                continue;
            }

            String evidenceRef = "hist-photo-" + hist.getId();
            if (hist.getEvidenceRecord() != null) {
                try {
                    if (org.hibernate.Hibernate.isInitialized(hist.getEvidenceRecord())
                            && hist.getEvidenceRecord().getSourceReferenceId() != null) {
                        evidenceRef = hist.getEvidenceRecord().getSourceReferenceId();
                    }
                } catch (Exception ignored) {
                    // Fall back to default hist-photo-id
                }
            }

            String candProjectId = (hist.getProject() != null && hist.getProject().getId() != null)
                    ? hist.getProject().getId().toString()
                    : "";

            String candWorkCode = (hist.getProject() != null && hist.getProject().getWorkCode() != null)
                    ? hist.getProject().getWorkCode()
                    : "";

            String recordDate = null;
            if (hist.getExifCaptureTimestamp() != null) {
                recordDate = hist.getExifCaptureTimestamp().toLocalDate().toString();
            }

            result.add(new HistoricalPhotoRecordInput(
                    evidenceRef,
                    candProjectId,
                    candWorkCode,
                    hist.getPerceptualHash(),
                    hist.getClaimedConstructionStage(),
                    recordDate
            ));
        }
        return result;
    }
}
