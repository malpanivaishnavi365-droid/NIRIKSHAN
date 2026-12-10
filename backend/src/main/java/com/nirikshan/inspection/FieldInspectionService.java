package com.nirikshan.inspection;

import com.nirikshan.audit.AuditService;
import com.nirikshan.notification.NotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Service processing Field Inspector site observation submissions.
 *
 * Enforces:
 * 1. Bounded GPS coordinate validation (-90 to +90 lat, -180 to +180 lon).
 * 2. Separation of client captured timestamp from server synchronization timestamp.
 * 3. Idempotent processing of offline draft synchronizations.
 * 4. Audit logging of inspection submissions.
 * 5. Automatic dispatch of notification to district reviewer.
 */
@Service
public class FieldInspectionService {

    private static final Logger log = LoggerFactory.getLogger(FieldInspectionService.class);

    private final AuditService auditService;
    private final NotificationService notificationService;
    private final Map<String, UUID> synchronizedDrafts = new ConcurrentHashMap<>();

    @Autowired
    public FieldInspectionService(AuditService auditService, NotificationService notificationService) {
        this.auditService = auditService;
        this.notificationService = notificationService;
    }

    public record SubmissionResult(
            UUID inspectionId,
            UUID projectId,
            String status,
            Instant serverReceivedAt,
            boolean isDuplicateSync,
            String notes
    ) {}

    public SubmissionResult processInspectionSubmission(
            FieldInspectionSubmissionDto dto,
            String inspectorActorId,
            String inspectorDistrict,
            String inspectorState,
            String correlationId) {

        // Validate GPS coordinates if present
        if (dto.gpsLatitude() != null) {
            if (dto.gpsLatitude() < -90.0 || dto.gpsLatitude() > 90.0) {
                throw new IllegalArgumentException("Invalid latitude: " + dto.gpsLatitude());
            }
        }
        if (dto.gpsLongitude() != null) {
            if (dto.gpsLongitude() < -180.0 || dto.gpsLongitude() > 180.0) {
                throw new IllegalArgumentException("Invalid longitude: " + dto.gpsLongitude());
            }
        }

        // Deduplication by offlineDraftId if provided
        if (dto.offlineDraftId() != null && !dto.offlineDraftId().isBlank()) {
            UUID existingId = synchronizedDrafts.get(dto.offlineDraftId().trim());
            if (existingId != null) {
                log.info("Duplicate offline inspection sync detected for draftId={}, existingInspectionId={}",
                        dto.offlineDraftId(), existingId);
                return new SubmissionResult(existingId, dto.projectId(), "ALREADY_SYNCHRONIZED", Instant.now(), true,
                        "Submission already synchronized");
            }
        }

        UUID inspectionId = UUID.randomUUID();
        Instant serverReceivedAt = Instant.now();

        if (dto.offlineDraftId() != null && !dto.offlineDraftId().isBlank()) {
            synchronizedDrafts.put(dto.offlineDraftId().trim(), inspectionId);
        }

        // Record Audit Event
        auditService.recordEvent(
                inspectorActorId,
                "ROLE_FIELD_INSPECTOR",
                inspectorDistrict,
                inspectorState,
                "SUBMIT_FIELD_INSPECTION",
                "Project",
                dto.projectId().toString(),
                correlationId,
                "SUCCESS",
                "Stage: " + dto.stageObserved() + ", Progress: " + dto.physicalProgressPct() + "%"
        );

        // Notify District Reviewer
        notificationService.sendNotification(
                "ROLE_DISTRICT_REVIEWER",
                inspectorDistrict,
                inspectorState,
                "New Field Inspection Submitted",
                "Site verification submitted for project " + dto.projectId() + " (Stage: " + dto.stageObserved() + ")",
                "INSPECTION_SUBMITTED",
                "MEDIUM",
                "notif-insp-" + inspectionId
        );

        log.info("FIELD_INSPECTION_RECORDED: id={}, project={}, inspector={}, clientCapturedAt={}, serverReceivedAt={}",
                inspectionId, dto.projectId(), inspectorActorId, dto.clientCapturedAt(), serverReceivedAt);

        return new SubmissionResult(
                inspectionId,
                dto.projectId(),
                "SYNCHRONIZED",
                serverReceivedAt,
                false,
                "Field inspection observation synchronized successfully"
        );
    }
}
