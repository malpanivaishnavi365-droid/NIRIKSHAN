package com.nirikshan.citizen.service;

import com.nirikshan.citizen.dto.CitizenDtos.*;
import com.nirikshan.citizen.entity.AssetHandoverInformation;
import com.nirikshan.citizen.entity.ProjectPublicVerification;
import com.nirikshan.citizen.repository.AssetHandoverInformationRepository;
import com.nirikshan.citizen.repository.ProjectPublicVerificationRepository;
import com.nirikshan.entity.FieldInspectionReport;
import com.nirikshan.entity.Project;
import com.nirikshan.entity.ProjectPhoto;
import com.nirikshan.exception.ProjectNotFoundException;
import com.nirikshan.repository.FieldInspectionReportRepository;
import com.nirikshan.repository.ProjectPhotoRepository;
import com.nirikshan.repository.ProjectRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Read-only public transparency projection service.
 * Strictly strips all internal AI scores (VPS, DCI), risk levels, contractor grades,
 * and confidential reviewer remarks.
 */
@Service
public class PublicProjectService {

    private final ProjectRepository projectRepository;
    private final ProjectPhotoRepository photoRepository;
    private final FieldInspectionReportRepository inspectionRepository;
    private final ProjectPublicVerificationRepository verificationRepository;
    private final AssetHandoverInformationRepository handoverRepository;

    public PublicProjectService(
            ProjectRepository projectRepository,
            ProjectPhotoRepository photoRepository,
            FieldInspectionReportRepository inspectionRepository,
            ProjectPublicVerificationRepository verificationRepository,
            AssetHandoverInformationRepository handoverRepository) {
        this.projectRepository = projectRepository;
        this.photoRepository = photoRepository;
        this.inspectionRepository = inspectionRepository;
        this.verificationRepository = verificationRepository;
        this.handoverRepository = handoverRepository;
    }

    @Transactional(readOnly = true)
    public Page<PublicProjectSummaryDto> listPublicProjects(
            String district, String category, String status, String search, int page, int size) {
        int clampedSize = Math.min(Math.max(size, 1), 100);
        int safePage = Math.max(page, 0);

        List<Project> all = projectRepository.findAll();
        String normSearch = search == null ? "" : search.trim().toLowerCase();

        List<Project> filtered = all.stream()
                .filter(p -> district == null || district.isBlank() || district.equalsIgnoreCase("ALL")
                        || district.equalsIgnoreCase(p.getDistrict()))
                .filter(p -> category == null || category.isBlank() || category.equalsIgnoreCase("ALL")
                        || matchesCategoryFilter(p.getWorkCategory(), category))
                .filter(p -> status == null || status.isBlank() || status.equalsIgnoreCase("ALL")
                        || status.equalsIgnoreCase(p.getStatus()))
                .filter(p -> normSearch.isEmpty()
                        || (p.getTitle() != null && p.getTitle().toLowerCase().contains(normSearch))
                        || (p.getWorkCode() != null && p.getWorkCode().toLowerCase().contains(normSearch))
                        || (p.getVillageTown() != null && p.getVillageTown().toLowerCase().contains(normSearch))
                        || (p.getBlockTehsil() != null && p.getBlockTehsil().toLowerCase().contains(normSearch)))
                .sorted(Comparator.comparing(Project::getSanctionDate, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();

        int start = Math.min(safePage * clampedSize, filtered.size());
        int end = Math.min(start + clampedSize, filtered.size());
        List<PublicProjectSummaryDto> content = filtered.subList(start, end).stream()
                .map(this::toPublicSummaryDto)
                .toList();

        return new PageImpl<>(content, PageRequest.of(safePage, clampedSize), filtered.size());
    }

    @Transactional(readOnly = true)
    public PublicProjectSummaryDto getPublicProject(UUID projectId) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ProjectNotFoundException("Public project not found: " + projectId));
        return toPublicSummaryDto(project);
    }

    private boolean matchesCategoryFilter(String workCategory, String filter) {
        String cat = workCategory == null ? "" : workCategory.trim().toUpperCase();
        String target = filter.trim().toUpperCase();
        if ("OTHER".equals(target)) {
            return !"EDUCATION".equals(cat) && !"HEALTH".equals(cat)
                    && !"DRINKING_WATER".equals(cat) && !"ROADS".equals(cat);
        }
        return cat.equals(target);
    }

    private PublicProjectSummaryDto toPublicSummaryDto(Project p) {
        Double lat = p.getLocationGeom() != null ? p.getLocationGeom().getY() : null;
        Double lon = p.getLocationGeom() != null ? p.getLocationGeom().getX() : null;

        LocalDate recommendedDate = null;

        String agencyName = p.getImplementingAgency() != null ? p.getImplementingAgency().getAgencyName() : null;
        PublicVerificationInfoDto verificationDto = resolveVerificationInfo(p);
        AssetHandoverPublicDto handoverDto = handoverRepository.findByProjectId(p.getId())
                .map(this::toHandoverDto)
                .orElse(null);

        List<PublicPhotoDto> photos = photoRepository.findByProjectId(p.getId()).stream()
                .filter(ph -> ph.getEvidenceRecord() != null
                        && ("VERIFIED".equalsIgnoreCase(ph.getEvidenceRecord().getVerificationStatus())
                        || "PUBLIC_APPROVED".equalsIgnoreCase(ph.getEvidenceRecord().getVerificationStatus())))
                .map(this::toPublicPhotoDto)
                .toList();

        return new PublicProjectSummaryDto(
                p.getId(),
                p.getWorkCode(),
                p.getTitle(),
                p.getDescription(),
                p.getWorkCategory(),
                p.getState(),
                p.getDistrict(),
                p.getBlockTehsil(),
                p.getVillageTown(),
                lat,
                lon,
                p.getSanctionedAmount(),
                p.getCumulativeExpenditure(),
                p.getReportedPhysicalProgressPct(),
                p.getStatus(),
                recommendedDate,
                p.getSanctionDate(),
                p.getStipulatedCompletionDate(),
                p.getActualCompletionDate(),
                agencyName,
                verificationDto,
                handoverDto,
                photos
        );
    }

    private PublicVerificationInfoDto resolveVerificationInfo(Project p) {
        return verificationRepository.findByProjectId(p.getId())
                .map(v -> new PublicVerificationInfoDto(
                        v.getVerificationLabel(),
                        v.getSourceSystem(),
                        v.getLastUpdatedAt(),
                        v.getVerificationDate(),
                        v.getPublicSummary()
                ))
                .orElseGet(() -> {
                    List<FieldInspectionReport> inspections = inspectionRepository.findByProjectIdOrderByInspectionDateDesc(p.getId());
                    if (!inspections.isEmpty()) {
                        FieldInspectionReport latest = inspections.get(0);
                        return new PublicVerificationInfoDto(
                                "FIELD_VERIFIED",
                                "Authorized Field Inspection Record",
                                p.getUpdatedAt(),
                                latest.getInspectionDate(),
                                "Independent field inspection recorded on " + latest.getInspectionDate() + "."
                        );
                    }
                    if (p.getCumulativeExpenditure() != null && p.getCumulativeExpenditure().compareTo(BigDecimal.ZERO) > 0) {
                        return new PublicVerificationInfoDto(
                                "PAYMENT_RELEASED",
                                "Implementing Agency / PFMS Payment Record",
                                p.getUpdatedAt(),
                                null,
                                "Funds released against reported work; payment release alone is not independent physical completion proof."
                        );
                    }
                    if (p.getReportedPhysicalProgressPct() != null && p.getReportedPhysicalProgressPct().compareTo(BigDecimal.ZERO) > 0) {
                        return new PublicVerificationInfoDto(
                                "AGENCY_REPORTED",
                                "Implementing Agency Progress Report",
                                p.getUpdatedAt(),
                                null,
                                "Progress is agency-reported; independent field verification is pending."
                        );
                    }
                    return new PublicVerificationInfoDto(
                            "VERIFICATION_PENDING",
                            "Project Master Record",
                            p.getUpdatedAt(),
                            null,
                            "Verification information is pending field inspection."
                    );
                });
    }

    private AssetHandoverPublicDto toHandoverDto(AssetHandoverInformation h) {
        return new AssetHandoverPublicDto(
                h.getAssetName(),
                h.getAssetType(),
                h.getImplementingAgencyName(),
                h.getUserAgencyName(),
                h.getHandoverDate(),
                h.getAssetRegisterRef(),
                h.getMaintenanceAgencyName(),
                h.getMaintenanceContactPublic()
        );
    }

    private PublicPhotoDto toPublicPhotoDto(ProjectPhoto ph) {
        boolean hasGps = ph.getExifLatitude() != null && ph.getExifLongitude() != null;
        String reliabilityNote = hasGps
                ? "EXIF GPS metadata present; metadata alone does not independently prove construction authenticity."
                : "GPS metadata unavailable";
        String uri = ph.getEvidenceRecord() != null ? ph.getEvidenceRecord().getDocumentReferenceUri() : null;

        return new PublicPhotoDto(
                ph.getId(),
                ph.getClaimedConstructionStage(),
                ph.getExifCaptureTimestamp(),
                ph.getExifLatitude(),
                ph.getExifLongitude(),
                ph.getGeodeticDistanceMeters(),
                hasGps,
                reliabilityNote,
                uri
        );
    }
}
