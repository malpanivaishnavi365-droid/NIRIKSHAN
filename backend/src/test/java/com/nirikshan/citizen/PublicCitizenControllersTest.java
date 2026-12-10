package com.nirikshan.citizen;

import com.nirikshan.citizen.controller.CitizenObservationController;
import com.nirikshan.citizen.controller.CitizenReviewController;
import com.nirikshan.citizen.controller.JanAavashyaktaController;
import com.nirikshan.citizen.controller.PublicProjectController;
import com.nirikshan.citizen.dto.CitizenDtos.PublicProjectSummaryDto;
import com.nirikshan.citizen.dto.CitizenDtos.PublicVerificationInfoDto;
import com.nirikshan.citizen.service.CitizenObservationService;
import com.nirikshan.citizen.service.JanAavashyaktaService;
import com.nirikshan.citizen.service.PublicProjectService;
import com.nirikshan.citizen.service.PublicRateLimiter;
import com.nirikshan.config.JwtRoleConverter;
import com.nirikshan.config.RestAccessDeniedHandler;
import com.nirikshan.config.RestAuthenticationEntryPoint;
import com.nirikshan.config.SecurityConfig;
import com.nirikshan.exception.GlobalExceptionHandler;
import com.nirikshan.security.ProjectSecurityService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = {
        PublicProjectController.class,
        JanAavashyaktaController.class,
        CitizenObservationController.class,
        CitizenReviewController.class
})
@ActiveProfiles("test")
@Import({
        SecurityConfig.class,
        JwtRoleConverter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class,
        PublicRateLimiter.class
})
class PublicCitizenControllersTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean private PublicProjectService publicProjectService;
    @MockBean private JanAavashyaktaService janAavashyaktaService;
    @MockBean private CitizenObservationService citizenObservationService;
    @MockBean private ProjectSecurityService projectSecurityService;

    @Test
    void publicProjectsEndpointIsAccessibleWithoutAuthAndExcludesInternalFields() throws Exception {
        PublicProjectSummaryDto dto = new PublicProjectSummaryDto(
                UUID.randomUUID(), "MPLADS-2024-VNS-001", "CC Road", "Road desc", "ROADS",
                "Uttar Pradesh", "Varanasi", "Baragaon", "Baragaon", 25.4851, 82.8122,
                new BigDecimal("1500000"), new BigDecimal("1100000"), new BigDecimal("75"),
                "IN_PROGRESS", null, null, null, null, "PWD",
                new PublicVerificationInfoDto("PAYMENT_RELEASED", "PFMS", null, null, "Note"),
                null, List.of()
        );
        when(publicProjectService.listPublicProjects(any(), any(), any(), any(), anyInt(), anyInt()))
                .thenReturn(new PageImpl<>(List.of(dto)));

        mockMvc.perform(get("/public/projects"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].workCode").value("MPLADS-2024-VNS-001"))
                .andExpect(jsonPath("$.content[0].verificationPriorityScore").doesNotExist())
                .andExpect(jsonPath("$.content[0].dataCompletenessIndex").doesNotExist());
    }

    @Test
    void invalidCitizenRequestReturns400() throws Exception {
        mockMvc.perform(post("/public/requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"ab\",\"consentGiven\":false}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void reviewerEndpointsRequireAuthentication() throws Exception {
        mockMvc.perform(get("/reviewer/citizen/requests"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(roles = "FIELD_INSPECTOR")
    void fieldInspectorCannotAccessReviewerCitizenQueue() throws Exception {
        mockMvc.perform(get("/reviewer/citizen/requests"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "GUEST")
    void guestCannotAccessReviewerObservationQueue() throws Exception {
        mockMvc.perform(get("/reviewer/citizen/observations"))
                .andExpect(status().isForbidden());
    }
}
