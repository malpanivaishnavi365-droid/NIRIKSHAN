package com.nirikshan.citizen.service;

import com.nirikshan.audit.AuditService;
import com.nirikshan.citizen.dto.CitizenDtos.*;
import com.nirikshan.citizen.entity.CitizenObservation;
import com.nirikshan.citizen.entity.ObservationAttachment;
import com.nirikshan.citizen.repository.CitizenObservationRepository;
import com.nirikshan.citizen.repository.ObservationAttachmentRepository;
import com.nirikshan.entity.Project;
import com.nirikshan.evidence.FileValidationService;
import com.nirikshan.evidence.LocalStorageService;
import com.nirikshan.exception.ProjectNotFoundException;
import com.nirikshan.repository.ProjectRepository;
import com.nirikshan.security.ProjectSecurityService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.time.Year;
import java.util.Set;
import java.util.UUID;

/**
 * Service managing Citizen Ground Observations on existing sanctioned projects.
 * Strictly separate from Jan Aavashyakta (new development requests).
 */
@Service
public class CitizenObservationService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String ALPHANUM = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final Set<String> ALLOWED_CATEGORIES = Set.of(
            "INFO_BOARD_MISSING", "FACILITY_LOCKED", "WORK_INCOMPLETE",
            "NOT_STARTED", "MAINTENANCE_NEEDED", "OTHER_FACTUAL"
    );

    private final CitizenObservationRepository observationRepository;
    private final ObservationAttachmentRepository attachmentRepository;
    private final ProjectRepository projectRepository;
    private final FileValidationService fileValidationService;
    private final LocalStorageService localStorageService;
    private final AuditService auditService;

    public CitizenObservationService(
            CitizenObservationRepository observationRepository,
            ObservationAttachmentRepository attachmentRepository,
            ProjectRepository projectRepository,
            FileValidationService fileValidationService,
            LocalStorageService localStorageService,
            AuditService auditService) {
        this.observationRepository = observationRepository;
        this.attachmentRepository = attachmentRepository;
        this.projectRepository = projectRepository;
        this.fileValidationService = fileValidationService;
        this.localStorageService = localStorageService;
        this.auditService = auditService;
    }

    @Transactional
    public ObservationCreationResponse submitObservation(CreateCitizenObservationDto dto) {
        Project project = projectRepository.findById(dto.projectId())
                .orElseThrow(() -> new ProjectNotFoundException("Project not found: " + dto.projectId()));

        String cat = dto.observationCategory().trim().toUpperCase();
        if (!ALLOWED_CATEGORIES.contains(cat)) {
            throw new IllegalArgumentException("Unsupported observation category: " + cat);
        }

        CitizenObservation obs = new CitizenObservation();
        obs.setReferenceId("OBS-" + Year.now().getValue() + "-" + generateRandomCode(10));
        obs.setProjectId(project.getId());
        obs.setObservationCategory(cat);
        obs.setDescription(dto.description().trim());
        obs.setCitizenContactPrivate(dto.citizenContactPrivate() == null || dto.citizenContactPrivate().isBlank()
                ? null : dto.citizenContactPrivate().trim());
        obs.setStatus("ROUTED_TO_REVIEWER");
        obs.setModerationStatus("PENDING_MODERATION");
        CitizenObservation saved = observationRepository.save(obs);

        auditService.recordEvent("CITIZEN_PUBLIC", "ROLE_GUEST", project.getDistrict(), project.getState(),
                "SUBMIT_GROUND_OBSERVATION", "CitizenObservation", saved.getReferenceId(),
                UUID.randomUUID().toString(), "SUCCESS", "ROUTED_TO_REVIEWER");

        return new ObservationCreationResponse(
                saved.getReferenceId(),
                saved.getReferenceId(),
                saved.getStatus(),
                saved.getModerationStatus(),
                "Observation routed privately to the authorized District Reviewer queue for factual verification. Raw submissions are not published as verified facts."
        );
    }

    @Transactional(readOnly = true)
    public ObservationTrackingDto trackObservation(String referenceId) {
        CitizenObservation obs = observationRepository.findByReferenceId(referenceId)
                .orElseThrow(() -> new IllegalArgumentException("Observation reference not found."));
        return new ObservationTrackingDto(
                obs.getReferenceId(),
                obs.getProjectId(),
                obs.getObservationCategory(),
                obs.getStatus(),
                obs.getModerationStatus(),
                obs.getSubmittedAt(),
                obs.getUpdatedAt()
        );
    }

    @Transactional
    public PublicAttachmentDto uploadAttachment(UUID observationId, MultipartFile file) {
        CitizenObservation obs = observationRepository.findById(observationId)
                .orElseThrow(() -> new IllegalArgumentException("Observation not found: " + observationId));
        try {
            byte[] bytes = file.getBytes();
            FileValidationService.ValidationResult validation = fileValidationService.validate(file.getOriginalFilename(), bytes);
            if (!validation.isValid()) {
                throw new IllegalArgumentException(validation.errorMessage());
            }
            String relativePath = "observations/" + obs.getId() + "/" + validation.sha256Digest() + "_" + validation.sanitizedFilename();
            String storageUri = localStorageService.store(relativePath, new java.io.ByteArrayInputStream(bytes)).toString();

            ObservationAttachment att = new ObservationAttachment();
            att.setObservationId(obs.getId());
            att.setOriginalFilename(validation.sanitizedFilename());
            att.setStorageUri(storageUri);
            att.setMimeType(validation.detectedFormat());
            att.setFileSizeBytes(validation.sizeBytes());
            att.setSha256Hash(validation.sha256Digest());
            att.setModerationStatus("PENDING_MODERATION");
            ObservationAttachment saved = attachmentRepository.save(att);

            return new PublicAttachmentDto(
                    saved.getId(), "PHOTO", saved.getOriginalFilename(),
                    saved.getMimeType(), saved.getFileSizeBytes(), saved.getUploadedAt()
            );
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Failed to read uploaded attachment.", e);
        }
    }

    @Transactional(readOnly = true)
    public Page<ReviewerObservationViewDto> listForReviewer(
            ProjectSecurityService.UserGeographicScope scope, String status, int page, int size) {
        if (!scope.isAuthorized()) {
            throw new AccessDeniedException("Caller lacks geographic authorization to review citizen observations.");
        }
        String stateFilter = scope.isNationwide() ? null : scope.state();
        String districtFilter = scope.isNationwide() ? null : scope.district();
        String statusFilter = (status == null || status.isBlank() || "ALL".equalsIgnoreCase(status)) ? null : status.trim();

        return observationRepository.findForJurisdiction(stateFilter, districtFilter, statusFilter,
                PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 50)))
                .map(o -> new ReviewerObservationViewDto(
                        o.getId(), o.getReferenceId(), o.getProjectId(),
                        o.getObservationCategory(), o.getDescription(), o.getStatus(),
                        o.getModerationStatus(), o.getReviewerNotePrivate(),
                        o.getReviewedByActor(), o.getReviewedAt(), o.getSubmittedAt()));
    }

    @Transactional
    public ReviewerObservationViewDto reviewObservation(
            UUID observationId, ProjectSecurityService.UserGeographicScope scope,
            String actorId, ObservationReviewDecisionDto dto) {
        if (!scope.isAuthorized()) {
            throw new AccessDeniedException("Caller lacks geographic authorization.");
        }
        CitizenObservation obs = observationRepository.findById(observationId)
                .orElseThrow(() -> new IllegalArgumentException("Observation not found: " + observationId));
        Project project = projectRepository.findById(obs.getProjectId())
                .orElseThrow(() -> new ProjectNotFoundException("Project not found: " + obs.getProjectId()));

        if (!scope.isNationwide()) {
            if (scope.state() != null && !scope.state().equalsIgnoreCase(project.getState())) {
                throw new AccessDeniedException("Cross-state observation review denied.");
            }
            if (scope.district() != null && !scope.district().equalsIgnoreCase(project.getDistrict())) {
                throw new AccessDeniedException("Cross-district observation review denied.");
            }
        }

        obs.setStatus(dto.status().trim().toUpperCase());
        obs.setModerationStatus(dto.moderationStatus().trim().toUpperCase());
        obs.setReviewerNotePrivate(dto.reviewerNotePrivate() != null ? dto.reviewerNotePrivate().trim() : null);
        obs.setReviewedByActor(actorId);
        obs.setReviewedAt(OffsetDateTime.now());
        CitizenObservation saved = observationRepository.save(obs);

        auditService.recordEvent(actorId, scope.primaryRole(), project.getDistrict(), project.getState(),
                "REVIEW_CITIZEN_OBSERVATION", "CitizenObservation", saved.getReferenceId(),
                UUID.randomUUID().toString(), "SUCCESS", saved.getStatus());

        return new ReviewerObservationViewDto(
                saved.getId(), saved.getReferenceId(), saved.getProjectId(),
                saved.getObservationCategory(), saved.getDescription(), saved.getStatus(),
                saved.getModerationStatus(), saved.getReviewerNotePrivate(),
                saved.getReviewedByActor(), saved.getReviewedAt(), saved.getSubmittedAt());
    }

    private static String generateRandomCode(int len) {
        StringBuilder sb = new StringBuilder(len);
        for (int i = 0; i < len; i++) {
            sb.append(ALPHANUM.charAt(RANDOM.nextInt(ALPHANUM.length())));
        }
        return sb.toString();
    }
}
