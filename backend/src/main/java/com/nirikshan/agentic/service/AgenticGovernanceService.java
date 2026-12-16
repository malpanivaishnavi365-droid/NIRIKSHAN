package com.nirikshan.agentic.service;

import com.nirikshan.agentic.entity.*;
import com.nirikshan.agentic.repository.*;
import com.nirikshan.audit.AuditService;
import com.nirikshan.citizen.entity.CitizenDevelopmentRequest;
import com.nirikshan.citizen.entity.CitizenObservation;
import com.nirikshan.citizen.entity.RequestStatusHistory;
import com.nirikshan.citizen.repository.CitizenDevelopmentRequestRepository;
import com.nirikshan.citizen.repository.CitizenObservationRepository;
import com.nirikshan.citizen.repository.RequestStatusHistoryRepository;
import com.nirikshan.notification.NotificationService;
import com.nirikshan.security.ProjectSecurityService;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.Year;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Shared Agentic Governance Service:
 * Handles Policy Gate persistence, SLA prediction & escalation,
 * Citizen Dispute reopening, and Sanitized Agent Observability.
 */
@Service
public class AgenticGovernanceService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String ALPHANUM = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final Pattern PHONE_RE = Pattern.compile("\\b(?:\\+?\\d[\\d\\s\\-]{7,}\\d)\\b");
    private static final Pattern EMAIL_RE = Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");

    public record DisputeCreateDto(
            @NotBlank String targetType, // REQUEST | OBSERVATION
            @NotBlank String targetReferenceId,
            @NotBlank @Size(min = 10, max = 2000) String disputeReason
    ) {}

    public record PolicyCheckInput(
            @NotBlank String targetEntityType,
            @NotNull UUID targetEntityId,
            @NotBlank String category,
            @NotBlank String text,
            double confidence,
            double evidenceCompleteness
    ) {}

    public record SlaCheckInput(
            @NotBlank String targetEntityType,
            @NotNull UUID targetEntityId,
            @NotBlank String referenceId,
            String district,
            String state,
            long ageHours,
            long slaDeadlineHours,
            int departmentPendingCount,
            int historicalSampleCount
    ) {}

    public record SanitizedTraceDto(
            String traceId,
            String agentName,
            String actorType,
            double confidence,
            long durationMs,
            String decisionSummary,
            String policyReason,
            String executionResult,
            OffsetDateTime executedAt
    ) {}

    private final AgentExecutionLogRepository executionLogRepository;
    private final PolicyEvaluationRecordRepository policyRepository;
    private final SlaPredictionRecordRepository slaRepository;
    private final CitizenDisputeRecordRepository disputeRepository;
    private final CitizenDevelopmentRequestRepository requestRepository;
    private final CitizenObservationRepository observationRepository;
    private final RequestStatusHistoryRepository historyRepository;
    private final NotificationService notificationService;
    private final AuditService auditService;

    public AgenticGovernanceService(
            AgentExecutionLogRepository executionLogRepository,
            PolicyEvaluationRecordRepository policyRepository,
            SlaPredictionRecordRepository slaRepository,
            CitizenDisputeRecordRepository disputeRepository,
            CitizenDevelopmentRequestRepository requestRepository,
            CitizenObservationRepository observationRepository,
            RequestStatusHistoryRepository historyRepository,
            NotificationService notificationService,
            AuditService auditService) {
        this.executionLogRepository = executionLogRepository;
        this.policyRepository = policyRepository;
        this.slaRepository = slaRepository;
        this.disputeRepository = disputeRepository;
        this.requestRepository = requestRepository;
        this.observationRepository = observationRepository;
        this.historyRepository = historyRepository;
        this.notificationService = notificationService;
        this.auditService = auditService;
    }

    @Transactional
    public CitizenDisputeRecord submitDisputeAndReopen(DisputeCreateDto dto) {
        String targetType = dto.targetType().trim().toUpperCase();
        String refId = dto.targetReferenceId().trim();
        String district = null;
        String state = "Uttar Pradesh";

        if ("REQUEST".equals(targetType)) {
            CitizenDevelopmentRequest req = requestRepository.findByReferenceId(refId)
                    .orElseThrow(() -> new IllegalArgumentException("Request reference not found: " + refId));
            String prev = req.getStatus();
            req.setStatus("UNDER_VERIFICATION");
            requestRepository.save(req);
            district = req.getDistrict();
            state = req.getState();

            RequestStatusHistory h = new RequestStatusHistory();
            h.setRequestId(req.getId());
            h.setPreviousStatus(prev);
            h.setNewStatus("UNDER_VERIFICATION");
            h.setChangedByActor("CITIZEN_PUBLIC");
            h.setChangedByRole("ROLE_GUEST");
            h.setReason("Reopened via Citizen Dispute: " + sanitizeText(dto.disputeReason()));
            historyRepository.save(h);
        } else if ("OBSERVATION".equals(targetType)) {
            CitizenObservation obs = observationRepository.findByReferenceId(refId)
                    .orElseThrow(() -> new IllegalArgumentException("Observation reference not found: " + refId));
            obs.setStatus("ROUTED_TO_REVIEWER");
            observationRepository.save(obs);
        } else {
            throw new IllegalArgumentException("Unsupported dispute targetType: " + targetType);
        }

        CitizenDisputeRecord dispute = new CitizenDisputeRecord();
        dispute.setDisputeReferenceId("DSP-" + Year.now().getValue() + "-" + randomCode(8));
        dispute.setTargetType(targetType);
        dispute.setTargetReferenceId(refId);
        dispute.setDisputeReason(dto.disputeReason().trim());
        dispute.setStatus("OPEN_REOPENED");
        dispute.setRoutedToDistrict(district);
        CitizenDisputeRecord saved = disputeRepository.save(dispute);

        notificationService.sendNotification(
                "DISTRICT_REVIEWER", district, state,
                "Citizen Dispute Reopened: " + refId,
                "Case reopened for authorized human review (" + saved.getDisputeReferenceId() + ").",
                "DISPUTE_REOPENED", "HIGH",
                "dispute-" + saved.getDisputeReferenceId()
        );

        auditService.recordEvent("CITIZEN_PUBLIC", "ROLE_GUEST", district, state,
                "CITIZEN_DISPUTE_REOPEN", "CitizenDisputeRecord", saved.getDisputeReferenceId(),
                UUID.randomUUID().toString(), "SUCCESS", "REOPENED");

        recordExecution("trace-" + UUID.randomUUID().toString().substring(0, 8),
                "ActionAgent", "AI_SYSTEM", "nirikshan-action-agent", 1.0, 4L,
                targetType, refId, "Reopened case upon citizen dispute", "Citizen dispute policy applied",
                "REOPEN_CASE", "SUCCESS");

        return saved;
    }

    @Transactional
    public PolicyEvaluationRecord evaluateAndPersistPolicy(
            ProjectSecurityService.UserGeographicScope scope, String actorId, PolicyCheckInput input) {
        if (!scope.isAuthorized()) {
            throw new AccessDeniedException("Caller lacks geographic authorization.");
        }
        String lower = input.text().toLowerCase();
        boolean sensitive = lower.contains("bribe") || lower.contains("corruption")
                || lower.contains("fraud") || lower.contains("threat")
                || lower.contains("harassment") || lower.contains("collapse")
                || lower.contains("रिश्वत") || lower.contains("भ्रष्टाचार") || lower.contains("लाच");

        String band = input.confidence() >= 0.85 ? "HIGH" : (input.confidence() >= 0.60 ? "MEDIUM" : "LOW");
        boolean humanRequired = sensitive || !"HIGH".equals(band);
        String outcome = sensitive || "LOW".equals(band)
                ? "MANDATORY_HUMAN_REVIEW"
                : ("MEDIUM".equals(band) ? "REVIEWER_CONFIRMATION" : "ROUTINE_ELIGIBLE");
        String reason = sensitive
                ? "Sensitive policy trigger: automatic closure blocked; mandatory human officer review required."
                : ("LOW".equals(band)
                ? "Low confidence below 0.60 threshold: mandatory human review required."
                : "Policy gate evaluated within configured confidence threshold.");

        PolicyEvaluationRecord rec = new PolicyEvaluationRecord();
        rec.setTargetEntityType(input.targetEntityType());
        rec.setTargetEntityId(input.targetEntityId());
        rec.setCategory(input.category());
        rec.setConfidence(BigDecimal.valueOf(Math.max(0.0, Math.min(1.0, input.confidence()))));
        rec.setConfidenceBand(band);
        rec.setSensitiveCase(sensitive);
        rec.setIdentityProtected(true);
        rec.setEvidenceCompleteness(BigDecimal.valueOf(Math.max(0.0, Math.min(1.0, input.evidenceCompleteness()))));
        rec.setOutcome(outcome);
        rec.setPolicyReason(reason);
        rec.setHumanReviewRequired(humanRequired);
        PolicyEvaluationRecord saved = policyRepository.save(rec);

        recordExecution("trace-" + UUID.randomUUID().toString().substring(0, 8),
                "PolicyAgent", "HUMAN_ASSISTED", actorId, input.confidence(), 3L,
                input.targetEntityType(), input.targetEntityId().toString(),
                "Policy outcome=" + outcome, reason, "POLICY_EVALUATE", "SUCCESS");

        return saved;
    }

    @Transactional
    public SlaPredictionRecord evaluateAndPersistSla(
            ProjectSecurityService.UserGeographicScope scope, SlaCheckInput input) {
        if (!scope.isAuthorized()) {
            throw new AccessDeniedException("Caller lacks geographic authorization.");
        }
        long remaining = input.slaDeadlineHours() - input.ageHours();
        double ratio = (double) input.ageHours() / Math.max(1L, input.slaDeadlineHours());
        double backlog = Math.min(0.25, input.departmentPendingCount() * 0.02);

        String risk;
        String bottleneck = null;
        String escalation = null;
        BigDecimal conf;
        String explanation;

        if (input.historicalSampleCount() < 3 && input.ageHours() <= 0) {
            risk = "UNAVAILABLE";
            conf = null;
            explanation = "Insufficient historical data and zero elapsed age for SLA prediction.";
        } else if (remaining <= 0 || ratio + backlog >= 0.90) {
            risk = "HIGH";
            bottleneck = "Approaching or exceeding SLA deadline under current queue load.";
            escalation = "Escalate to District Reviewer / District Authority supervisor.";
            conf = BigDecimal.valueOf(input.historicalSampleCount() >= 10 ? 0.78 : 0.45);
            explanation = "Elapsed " + input.ageHours() + "h of " + input.slaDeadlineHours() + "h SLA.";
        } else if (ratio + backlog >= 0.65) {
            risk = "MEDIUM";
            bottleneck = "Moderate queue workload.";
            escalation = "Send early SLA warning.";
            conf = BigDecimal.valueOf(input.historicalSampleCount() >= 10 ? 0.78 : 0.45);
            explanation = "Moderate SLA utilization (" + input.ageHours() + "h / " + input.slaDeadlineHours() + "h).";
        } else {
            risk = "LOW";
            conf = BigDecimal.valueOf(input.historicalSampleCount() >= 10 ? 0.78 : 0.45);
            explanation = "Within normal SLA window.";
        }

        SlaPredictionRecord rec = new SlaPredictionRecord();
        rec.setTargetEntityType(input.targetEntityType());
        rec.setTargetEntityId(input.targetEntityId());
        rec.setReferenceId(input.referenceId());
        rec.setDeadlineAt(OffsetDateTime.now().plusHours(remaining));
        rec.setRemainingHours(remaining);
        rec.setDelayRisk(risk);
        rec.setPredictedBottleneck(bottleneck);
        rec.setRecommendedEscalation(escalation);
        rec.setExplanation(explanation);
        rec.setConfidence(conf);
        SlaPredictionRecord saved = slaRepository.save(rec);

        if ("HIGH".equals(risk)) {
            notificationService.sendNotification(
                    "DISTRICT_REVIEWER", input.district(), input.state(),
                    "SLA Breach Risk Alert: " + input.referenceId(),
                    explanation + " " + escalation,
                    "SLA_WARNING", "HIGH",
                    "sla-high-" + input.referenceId()
            );
        }

        return saved;
    }

    @Transactional(readOnly = true)
    public List<CitizenDisputeRecord> listDisputesForReviewer(ProjectSecurityService.UserGeographicScope scope) {
        if (!scope.isAuthorized()) {
            throw new AccessDeniedException("Caller lacks geographic authorization.");
        }
        if (scope.isNationwide() || scope.district() == null) {
            return disputeRepository.findAllByOrderByCreatedAtDesc();
        }
        return disputeRepository.findByRoutedToDistrictIgnoreCaseOrderByCreatedAtDesc(scope.district());
    }

    @Transactional(readOnly = true)
    public List<SanitizedTraceDto> getSanitizedObservabilityTraces(int limit) {
        int clamped = Math.max(1, Math.min(limit, 100));
        return executionLogRepository.findAllByOrderByExecutedAtDesc(PageRequest.of(0, clamped)).stream()
                .map(l -> new SanitizedTraceDto(
                        l.getTraceId(),
                        l.getAgentName(),
                        l.getActorType(),
                        l.getConfidence() != null ? l.getConfidence().doubleValue() : 0.0,
                        l.getDurationMs(),
                        sanitizeText(l.getDecisionSummary()),
                        sanitizeText(l.getPolicyReason()),
                        l.getExecutionResult(),
                        l.getExecutedAt()
                ))
                .toList();
    }

    private void recordExecution(
            String traceId, String agentName, String actorType, String actorId,
            double confidence, long durationMs, String targetType, String targetId,
            String decisionSummary, String policyReason, String action, String result) {
        AgentExecutionLog log = new AgentExecutionLog();
        log.setTraceId(traceId);
        log.setAgentName(agentName);
        log.setActorType(actorType);
        log.setActorId(actorId);
        log.setModelProvider("nirikshan-deterministic-agent-v1");
        log.setConfidence(BigDecimal.valueOf(confidence));
        log.setDurationMs(durationMs);
        log.setTargetEntityType(targetType);
        log.setTargetEntityId(targetId);
        log.setDecisionSummary(sanitizeText(decisionSummary));
        log.setPolicyReason(sanitizeText(policyReason));
        log.setBackendAction(action);
        log.setExecutionResult(result);
        executionLogRepository.save(log);
    }

    private static String sanitizeText(String input) {
        if (input == null) return null;
        String cleaned = PHONE_RE.matcher(input).replaceAll("[REDACTED_PHONE]");
        cleaned = EMAIL_RE.matcher(cleaned).replaceAll("[REDACTED_EMAIL]");
        return cleaned.length() > 240 ? cleaned.substring(0, 240) : cleaned;
    }

    public record DepartmentLeaderboardEntry(
            String departmentName,
            String category,
            long totalRequests,
            long resolvedOrForwarded,
            long pendingReview,
            double resolutionRatePct,
            double onTimeSlaPct
    ) {}

    @Transactional(readOnly = true)
    public List<DepartmentLeaderboardEntry> getDepartmentLeaderboard(ProjectSecurityService.UserGeographicScope scope) {
        if (!scope.isAuthorized()) {
            throw new AccessDeniedException("Caller lacks geographic authorization.");
        }
        String state = scope.isNationwide() ? null : scope.state();
        String district = scope.district();
        List<CitizenDevelopmentRequest> rows = requestRepository
                .findForJurisdiction(state, district, null, PageRequest.of(0, 500))
                .getContent();

        Set<String> resolvedStatuses = Set.of(
                "FORWARDED_FOR_CONSIDERATION",
                "ACCEPTED_FOR_FURTHER_CONSIDERATION",
                "FIELD_VERIFICATION_COMPLETED",
                "CLOSED"
        );
        Map<String, List<CitizenDevelopmentRequest>> byCategory = new LinkedHashMap<>();
        for (CitizenDevelopmentRequest r : rows) {
            String cat = r.getCategory() != null ? r.getCategory().toUpperCase() : "OTHER";
            byCategory.computeIfAbsent(cat, k -> new ArrayList<>()).add(r);
        }

        OffsetDateTime now = OffsetDateTime.now();
        List<DepartmentLeaderboardEntry> board = new ArrayList<>();
        for (Map.Entry<String, List<CitizenDevelopmentRequest>> entry : byCategory.entrySet()) {
            String cat = entry.getKey();
            List<CitizenDevelopmentRequest> list = entry.getValue();
            long total = list.size();
            long resolved = list.stream().filter(r -> resolvedStatuses.contains(r.getStatus())).count();
            long pending = total - resolved;
            long onTime = list.stream().filter(r -> {
                if (resolvedStatuses.contains(r.getStatus())) return true;
                OffsetDateTime created = r.getCreatedAt() != null ? r.getCreatedAt() : now;
                return Duration.between(created, now).toHours() <= 168;
            }).count();
            double resPct = total == 0 ? 0.0 : Math.round((resolved * 1000.0) / total) / 10.0;
            double slaPct = total == 0 ? 0.0 : Math.round((onTime * 1000.0) / total) / 10.0;
            board.add(new DepartmentLeaderboardEntry(mapDepartmentName(cat), cat, total, resolved, pending, resPct, slaPct));
        }

        board.sort(Comparator.comparingDouble(DepartmentLeaderboardEntry::resolutionRatePct).reversed()
                .thenComparingLong(DepartmentLeaderboardEntry::totalRequests).reversed());
        return board;
    }

    private static String mapDepartmentName(String category) {
        return switch (category) {
            case "DRINKING_WATER" -> "Rural Water Supply / Jal Nigam";
            case "ROADS" -> "Public Works Dept (PWD)";
            case "EDUCATION" -> "District Basic Education";
            case "HEALTH" -> "District CMO / Health";
            case "ENERGY" -> "State Renewable Energy / UPNEDA";
            case "COMMUNITY_BUILDINGS" -> "Panchayati Raj / Rural Dev";
            default -> "District Planning Office";
        };
    }

    private static String randomCode(int len) {
        StringBuilder sb = new StringBuilder(len);
        for (int i = 0; i < len; i++) {
            sb.append(ALPHANUM.charAt(RANDOM.nextInt(ALPHANUM.length())));
        }
        return sb.toString();
    }
}
