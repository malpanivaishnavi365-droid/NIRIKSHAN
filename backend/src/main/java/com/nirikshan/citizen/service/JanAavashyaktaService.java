package com.nirikshan.citizen.service;

import com.nirikshan.audit.AuditService;
import com.nirikshan.citizen.dto.CitizenDtos.*;
import com.nirikshan.citizen.entity.*;
import com.nirikshan.citizen.repository.*;
import com.nirikshan.evidence.FileValidationService;
import com.nirikshan.evidence.LocalStorageService;
import com.nirikshan.security.ProjectSecurityService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Year;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Service managing Jan Aavashyakta (Citizen Development Request Board).
 * Strictly separated from Citizen Ground Observations and official MPLADS sanctions.
 */
@Service
public class JanAavashyaktaService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String ALPHANUM = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final Set<String> ALLOWED_STATUSES = Set.of(
            "SUBMITTED", "RECEIVED", "INITIAL_REVIEW", "CLARIFICATION_REQUIRED",
            "UNDER_VERIFICATION", "FIELD_VERIFICATION_COMPLETED",
            "UNDER_ELIGIBILITY_ASSESSMENT", "FORWARDED_FOR_CONSIDERATION",
            "ACCEPTED_FOR_FURTHER_CONSIDERATION", "NOT_ELIGIBLE", "CLOSED"
    );

    private final CitizenDevelopmentRequestRepository requestRepository;
    private final RequestAttachmentRepository attachmentRepository;
    private final RequestSupportRepository supportRepository;
    private final RequestStatusHistoryRepository historyRepository;
    private final RequestReviewRepository reviewRepository;
    private final RequestVerificationRepository verificationRepository;
    private final FileValidationService fileValidationService;
    private final LocalStorageService localStorageService;
    private final AuditService auditService;

    public JanAavashyaktaService(
            CitizenDevelopmentRequestRepository requestRepository,
            RequestAttachmentRepository attachmentRepository,
            RequestSupportRepository supportRepository,
            RequestStatusHistoryRepository historyRepository,
            RequestReviewRepository reviewRepository,
            RequestVerificationRepository verificationRepository,
            FileValidationService fileValidationService,
            LocalStorageService localStorageService,
            AuditService auditService) {
        this.requestRepository = requestRepository;
        this.attachmentRepository = attachmentRepository;
        this.supportRepository = supportRepository;
        this.historyRepository = historyRepository;
        this.reviewRepository = reviewRepository;
        this.verificationRepository = verificationRepository;
        this.fileValidationService = fileValidationService;
        this.localStorageService = localStorageService;
        this.auditService = auditService;
    }

    @Transactional
    public CitizenRequestCreationResponse createRequest(CreateCitizenRequestDto dto) {
        String referenceId = generateReferenceId("JA");
        String rawTrackingToken = generateRandomCode(16);

        CitizenDevelopmentRequest entity = new CitizenDevelopmentRequest();
        entity.setReferenceId(referenceId);
        entity.setTrackingTokenHash(sha256(rawTrackingToken));
        entity.setTitle(dto.title().trim());
        entity.setCategory(dto.category().trim().toUpperCase());
        entity.setState(dto.state().trim());
        entity.setDistrict(dto.district().trim());
        entity.setBlockTaluka(trimOrNull(dto.blockTaluka()));
        entity.setGramPanchayat(trimOrNull(dto.gramPanchayat()));
        entity.setVillageLocality(dto.villageLocality().trim());
        entity.setDescription(dto.description().trim());
        entity.setReasonForNeed(dto.reasonForNeed().trim());
        entity.setEstimatedPeopleAffected(dto.estimatedPeopleAffected());
        entity.setLatitude(dto.latitude());
        entity.setLongitude(dto.longitude());
        entity.setCitizenNamePrivate(trimOrNull(dto.citizenNamePrivate()));
        entity.setCitizenContactPrivate(trimOrNull(dto.citizenContactPrivate()));
        entity.setConsentGiven(dto.consentGiven());
        entity.setStatus("SUBMITTED");
        entity.setModerationStatus("PENDING_MODERATION");
        entity.setEligibilityStatus("NOT_ASSESSED");
        entity.setSupportCount(0);

        CitizenDevelopmentRequest saved = requestRepository.save(entity);

        RequestStatusHistory history = new RequestStatusHistory();
        history.setRequestId(saved.getId());
        history.setPreviousStatus(null);
        history.setNewStatus("SUBMITTED");
        history.setChangedByActor("CITIZEN_PUBLIC");
        history.setChangedByRole("ROLE_GUEST");
        history.setReason("Citizen development request submitted; pending moderation and initial review.");
        historyRepository.save(history);

        auditService.recordEvent("CITIZEN_PUBLIC", "ROLE_GUEST", saved.getDistrict(), saved.getState(),
                "CREATE_CITIZEN_REQUEST", "CitizenDevelopmentRequest", saved.getReferenceId(),
                UUID.randomUUID().toString(), "SUCCESS", "SUBMITTED");

        return new CitizenRequestCreationResponse(
                saved.getReferenceId(),
                rawTrackingToken,
                saved.getStatus(),
                saved.getModerationStatus(),
                "This is a citizen development demand submitted for consideration. It is not an official MPLADS sanction or guarantee of funding."
        );
    }

    @Transactional(readOnly = true)
    public Page<PublicRequestDto> listPublicApproved(String district, String category, String status, int page, int size) {
        int clampedSize = Math.min(Math.max(size, 1), 50);
        Page<CitizenDevelopmentRequest> results = requestRepository.findPublicApproved(
                blankToNull(district), blankToNull(category), blankToNull(status), PageRequest.of(Math.max(page, 0), clampedSize));
        return results.map(r -> toPublicDto(r, false));
    }

    @Transactional(readOnly = true)
    public PublicRequestDto trackRequest(String referenceId, String trackingToken) {
        CitizenDevelopmentRequest req = requestRepository.findByReferenceId(referenceId)
                .orElseThrow(() -> new IllegalArgumentException("Request reference not found."));
        if (trackingToken == null || !sha256(trackingToken.trim()).equals(req.getTrackingTokenHash())) {
            throw new AccessDeniedException("Invalid tracking token for request reference.");
        }
        return toPublicDto(req, true);
    }

    @Transactional
    public SupportResponseDto supportRequest(String referenceId, String supporterFingerprintRaw) {
        CitizenDevelopmentRequest req = requestRepository.findByReferenceId(referenceId)
                .orElseThrow(() -> new IllegalArgumentException("Request reference not found."));
        if (!"APPROVED_FOR_PUBLIC".equalsIgnoreCase(req.getModerationStatus())) {
            throw new IllegalStateException("Only moderated and published requests can receive community support.");
        }

        String fingerprintHash = sha256(supporterFingerprintRaw);
        if (supportRepository.existsByRequestIdAndSupporterFingerprintHash(req.getId(), fingerprintHash)) {
            return new SupportResponseDto(
                    req.getReferenceId(),
                    req.getSupportCount(),
                    true,
                    "Duplicate support prevented. Community support does not determine official priority or MPLADS eligibility."
            );
        }

        RequestSupport support = new RequestSupport();
        support.setRequestId(req.getId());
        support.setSupporterFingerprintHash(fingerprintHash);
        supportRepository.save(support);

        req.setSupportCount(req.getSupportCount() + 1);
        requestRepository.save(req);

        return new SupportResponseDto(
                req.getReferenceId(),
                req.getSupportCount(),
                false,
                "Community support recorded. Support count is a civic signal and does not imply official eligibility."
        );
    }

    @Transactional
    public PublicAttachmentDto uploadAttachment(UUID requestId, String attachmentType, MultipartFile file) {
        CitizenDevelopmentRequest req = requestRepository.findById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("Request not found: " + requestId));
        try {
            byte[] bytes = file.getBytes();
            FileValidationService.ValidationResult validation = fileValidationService.validate(file.getOriginalFilename(), bytes);
            if (!validation.isValid()) {
                throw new IllegalArgumentException(validation.errorMessage());
            }
            String relativePath = "requests/" + req.getId() + "/" + validation.sha256Digest() + "_" + validation.sanitizedFilename();
            String storageUri = localStorageService.store(relativePath, new java.io.ByteArrayInputStream(bytes)).toString();

            RequestAttachment att = new RequestAttachment();
            att.setRequestId(req.getId());
            att.setAttachmentType(attachmentType != null ? attachmentType.toUpperCase() : "DOCUMENT");
            att.setOriginalFilename(validation.sanitizedFilename());
            att.setStorageUri(storageUri);
            att.setMimeType(validation.detectedFormat());
            att.setFileSizeBytes(validation.sizeBytes());
            att.setSha256Hash(validation.sha256Digest());
            att.setModerationStatus("PENDING_MODERATION");
            RequestAttachment saved = attachmentRepository.save(att);

            return new PublicAttachmentDto(
                    saved.getId(), saved.getAttachmentType(), saved.getOriginalFilename(),
                    saved.getMimeType(), saved.getFileSizeBytes(), saved.getUploadedAt()
            );
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Failed to read uploaded attachment.", e);
        }
    }

    @Transactional(readOnly = true)
    public Page<PublicRequestDto> listForReviewer(ProjectSecurityService.UserGeographicScope scope, String status, int page, int size) {
        if (!scope.isAuthorized()) {
            throw new AccessDeniedException("Caller lacks geographic authorization to review citizen requests.");
        }
        String stateFilter = scope.isNationwide() ? null : scope.state();
        String districtFilter = scope.isNationwide() ? null : scope.district();
        return requestRepository.findForJurisdiction(stateFilter, districtFilter, blankToNull(status),
                PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 50)))
                .map(r -> toPublicDto(r, true));
    }

    @Transactional
    public PublicRequestDto reviewRequest(
            UUID requestId, ProjectSecurityService.UserGeographicScope scope,
            String actorId, ReviewerDecisionDto dto) {
        CitizenDevelopmentRequest req = requireAuthorizedRequest(requestId, scope);
        String nextStatus = dto.newStatus().trim().toUpperCase();
        if (!ALLOWED_STATUSES.contains(nextStatus)) {
            throw new IllegalArgumentException("Unsupported request status: " + nextStatus);
        }

        String prevStatus = req.getStatus();
        req.setStatus(nextStatus);
        if (dto.moderationStatus() != null && !dto.moderationStatus().isBlank()) {
            req.setModerationStatus(dto.moderationStatus().trim().toUpperCase());
        }
        if (dto.eligibilityStatus() != null && !dto.eligibilityStatus().isBlank()) {
            req.setEligibilityStatus(dto.eligibilityStatus().trim().toUpperCase());
        }
        CitizenDevelopmentRequest saved = requestRepository.save(req);

        RequestReview review = new RequestReview();
        review.setRequestId(saved.getId());
        review.setReviewerId(actorId);
        review.setReviewerRole(scope.primaryRole());
        review.setReviewerDistrict(scope.district());
        review.setDecision(nextStatus);
        review.setEligibilityNote(dto.eligibilityStatus());
        review.setDecisionReason(dto.reason().trim());
        review.setClarificationPrompt(trimOrNull(dto.clarificationPrompt()));
        review.setForwardedToAuthority(trimOrNull(dto.forwardedToAuthority()));
        reviewRepository.save(review);

        RequestStatusHistory history = new RequestStatusHistory();
        history.setRequestId(saved.getId());
        history.setPreviousStatus(prevStatus);
        history.setNewStatus(nextStatus);
        history.setChangedByActor(actorId);
        history.setChangedByRole(scope.primaryRole());
        history.setReason(dto.reason().trim());
        historyRepository.save(history);

        auditService.recordEvent(actorId, scope.primaryRole(), scope.district(), scope.state(),
                "REVIEW_CITIZEN_REQUEST", "CitizenDevelopmentRequest", saved.getReferenceId(),
                UUID.randomUUID().toString(), "SUCCESS", nextStatus);

        return toPublicDto(saved, true);
    }

    @Transactional
    public void recordVerification(
            UUID requestId, ProjectSecurityService.UserGeographicScope scope,
            String actorId, RequestVerificationInputDto dto) {
        CitizenDevelopmentRequest req = requireAuthorizedRequest(requestId, scope);

        RequestVerification verification = new RequestVerification();
        verification.setRequestId(req.getId());
        verification.setVerifierId(actorId);
        verification.setVerifierRole(scope.primaryRole());
        verification.setVerificationOutcome(dto.verificationOutcome().trim().toUpperCase());
        verification.setSiteNotes(dto.siteNotes().trim());
        verification.setVerifiedLatitude(dto.verifiedLatitude());
        verification.setVerifiedLongitude(dto.verifiedLongitude());
        verificationRepository.save(verification);

        String prevStatus = req.getStatus();
        req.setStatus("FIELD_VERIFICATION_COMPLETED");
        requestRepository.save(req);

        RequestStatusHistory history = new RequestStatusHistory();
        history.setRequestId(req.getId());
        history.setPreviousStatus(prevStatus);
        history.setNewStatus("FIELD_VERIFICATION_COMPLETED");
        history.setChangedByActor(actorId);
        history.setChangedByRole(scope.primaryRole());
        history.setReason("Field verification outcome recorded: " + verification.getVerificationOutcome());
        historyRepository.save(history);

        auditService.recordEvent(actorId, scope.primaryRole(), scope.district(), scope.state(),
                "VERIFY_CITIZEN_REQUEST", "CitizenDevelopmentRequest", req.getReferenceId(),
                UUID.randomUUID().toString(), "SUCCESS", "FIELD_VERIFICATION_COMPLETED");
    }

    private CitizenDevelopmentRequest requireAuthorizedRequest(UUID requestId, ProjectSecurityService.UserGeographicScope scope) {
        if (!scope.isAuthorized()) {
            throw new AccessDeniedException("Caller lacks geographic authorization.");
        }
        CitizenDevelopmentRequest req = requestRepository.findById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("Citizen request not found: " + requestId));
        if (!scope.isNationwide()) {
            if (scope.state() != null && !scope.state().equalsIgnoreCase(req.getState())) {
                throw new AccessDeniedException("Cross-state access denied.");
            }
            if (scope.district() != null && !scope.district().equalsIgnoreCase(req.getDistrict())) {
                throw new AccessDeniedException("Cross-district access denied.");
            }
        }
        return req;
    }

    private PublicRequestDto toPublicDto(CitizenDevelopmentRequest r, boolean includeAllAttachments) {
        List<RequestAttachment> rawAttachments = includeAllAttachments
                ? attachmentRepository.findByRequestId(r.getId())
                : attachmentRepository.findByRequestIdAndModerationStatus(r.getId(), "APPROVED_FOR_PUBLIC");

        List<PublicAttachmentDto> attachments = rawAttachments.stream()
                .map(a -> new PublicAttachmentDto(
                        a.getId(), a.getAttachmentType(), a.getOriginalFilename(),
                        a.getMimeType(), a.getFileSizeBytes(), a.getUploadedAt()))
                .toList();

        List<RequestStatusHistoryDto> history = historyRepository.findByRequestIdOrderByChangedAtDesc(r.getId()).stream()
                .map(h -> new RequestStatusHistoryDto(
                        h.getPreviousStatus(), h.getNewStatus(), h.getChangedByRole(), h.getReason(), h.getChangedAt()))
                .toList();

        return new PublicRequestDto(
                r.getId(),
                r.getReferenceId(),
                r.getTitle(),
                r.getCategory(),
                r.getState(),
                r.getDistrict(),
                r.getBlockTaluka(),
                r.getGramPanchayat(),
                r.getVillageLocality(),
                r.getDescription(),
                r.getReasonForNeed(),
                r.getEstimatedPeopleAffected(),
                r.getLatitude(),
                r.getLongitude(),
                r.getStatus(),
                r.getModerationStatus(),
                r.getEligibilityStatus(),
                r.getSupportCount(),
                r.getOfficialMpRecommendationRef(),
                r.getOfficialSanctionOrderId(),
                r.getLinkedProjectId(),
                r.getCreatedAt(),
                r.getUpdatedAt(),
                attachments,
                history
        );
    }

    private static String generateReferenceId(String prefix) {
        return prefix + "-" + Year.now().getValue() + "-" + generateRandomCode(10);
    }

    private static String generateRandomCode(int len) {
        StringBuilder sb = new StringBuilder(len);
        for (int i = 0; i < len; i++) {
            sb.append(ALPHANUM.charAt(RANDOM.nextInt(ALPHANUM.length())));
        }
        return sb.toString();
    }

    private static String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    private static String trimOrNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }

    private static String blankToNull(String s) {
        return (s == null || s.isBlank() || "ALL".equalsIgnoreCase(s)) ? null : s.trim();
    }
}
