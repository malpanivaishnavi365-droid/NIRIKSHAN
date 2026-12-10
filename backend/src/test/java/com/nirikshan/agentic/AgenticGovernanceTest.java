package com.nirikshan.agentic;

import com.nirikshan.agentic.entity.CitizenDisputeRecord;
import com.nirikshan.agentic.entity.PolicyEvaluationRecord;
import com.nirikshan.agentic.entity.SlaPredictionRecord;
import com.nirikshan.agentic.repository.*;
import com.nirikshan.agentic.service.AgenticGovernanceService;
import com.nirikshan.agentic.service.AgenticGovernanceService.*;
import com.nirikshan.audit.AuditService;
import com.nirikshan.citizen.entity.CitizenDevelopmentRequest;
import com.nirikshan.citizen.repository.CitizenDevelopmentRequestRepository;
import com.nirikshan.citizen.repository.CitizenObservationRepository;
import com.nirikshan.citizen.repository.RequestStatusHistoryRepository;
import com.nirikshan.notification.NotificationService;
import com.nirikshan.security.ProjectSecurityService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AgenticGovernanceTest {

    @Mock private AgentExecutionLogRepository executionLogRepository;
    @Mock private PolicyEvaluationRecordRepository policyRepository;
    @Mock private SlaPredictionRecordRepository slaRepository;
    @Mock private CitizenDisputeRecordRepository disputeRepository;
    @Mock private CitizenDevelopmentRequestRepository requestRepository;
    @Mock private CitizenObservationRepository observationRepository;
    @Mock private RequestStatusHistoryRepository historyRepository;
    @Mock private NotificationService notificationService;
    @Mock private AuditService auditService;

    private AgenticGovernanceService service;

    @BeforeEach
    void setUp() {
        service = new AgenticGovernanceService(
                executionLogRepository, policyRepository, slaRepository, disputeRepository,
                requestRepository, observationRepository, historyRepository,
                notificationService, auditService
        );
    }

    @Test
    void citizenDisputeReopensCaseAndNotifiesReviewer() {
        UUID reqId = UUID.randomUUID();
        CitizenDevelopmentRequest req = new CitizenDevelopmentRequest();
        req.setId(reqId);
        req.setReferenceId("JA-2026-DISP0001");
        req.setStatus("CLOSED");
        req.setDistrict("Varanasi");
        req.setState("Uttar Pradesh");

        when(requestRepository.findByReferenceId("JA-2026-DISP0001")).thenReturn(Optional.of(req));
        when(disputeRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        CitizenDisputeRecord dispute = service.submitDisputeAndReopen(
                new DisputeCreateDto("REQUEST", "JA-2026-DISP0001", "Work was marked closed without site visit.")
        );

        assertEquals("OPEN_REOPENED", dispute.getStatus());
        assertEquals("UNDER_VERIFICATION", req.getStatus());
        verify(notificationService).sendNotification(eq("DISTRICT_REVIEWER"), eq("Varanasi"), eq("Uttar Pradesh"), any(), any(), eq("DISPUTE_REOPENED"), eq("HIGH"), any());
        verify(auditService).recordEvent(any(), any(), eq("Varanasi"), eq("Uttar Pradesh"), eq("CITIZEN_DISPUTE_REOPEN"), any(), any(), any(), any(), any());
    }

    @Test
    void sensitivePolicyForcesMandatoryHumanReview() {
        when(policyRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ProjectSecurityService.UserGeographicScope scope =
                new ProjectSecurityService.UserGeographicScope(false, "Uttar Pradesh", "Varanasi", "ROLE_DISTRICT_REVIEWER", true);

        PolicyEvaluationRecord rec = service.evaluateAndPersistPolicy(scope, "reviewer-vns",
                new PolicyCheckInput("REQUEST", UUID.randomUUID(), "ROADS", "Bribe demanded by contractor", 0.96, 0.90));

        assertTrue(rec.isSensitiveCase());
        assertTrue(rec.isHumanReviewRequired());
        assertEquals("MANDATORY_HUMAN_REVIEW", rec.getOutcome());
    }

    @Test
    void highSlaRiskTriggersEscalationNotification() {
        when(slaRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ProjectSecurityService.UserGeographicScope scope =
                new ProjectSecurityService.UserGeographicScope(false, "Uttar Pradesh", "Varanasi", "ROLE_DISTRICT_REVIEWER", true);

        SlaPredictionRecord sla = service.evaluateAndPersistSla(scope,
                new SlaCheckInput("REQUEST", UUID.randomUUID(), "JA-2026-SLA1", "Varanasi", "Uttar Pradesh", 160, 168, 10, 12));

        assertEquals("HIGH", sla.getDelayRisk());
        verify(notificationService).sendNotification(eq("DISTRICT_REVIEWER"), eq("Varanasi"), eq("Uttar Pradesh"), any(), any(), eq("SLA_WARNING"), eq("HIGH"), any());
    }

    @Test
    void unauthorizedCallerCannotListDisputes() {
        ProjectSecurityService.UserGeographicScope unauthorized =
                new ProjectSecurityService.UserGeographicScope(false, null, null, "ROLE_FIELD_INSPECTOR", false);

        assertThrows(AccessDeniedException.class, () -> service.listDisputesForReviewer(unauthorized));
    }
}
