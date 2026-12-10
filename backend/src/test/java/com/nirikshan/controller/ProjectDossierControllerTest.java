package com.nirikshan.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nirikshan.config.JwtRoleConverter;
import com.nirikshan.config.RestAccessDeniedHandler;
import com.nirikshan.config.RestAuthenticationEntryPoint;
import com.nirikshan.config.SecurityConfig;
import com.nirikshan.dto.*;
import com.nirikshan.exception.GlobalExceptionHandler;
import com.nirikshan.exception.ProjectNotFoundException;
import com.nirikshan.security.ProjectSecurityService;
import com.nirikshan.service.ProjectDossierService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = ProjectDossierController.class)
@ActiveProfiles("test")
@Import({
        SecurityConfig.class,
        JwtRoleConverter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class ProjectDossierControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private ProjectDossierService projectDossierService;

    @MockBean(name = "projectSecurityService")
    private ProjectSecurityService projectSecurityService;

    private UUID projectId;

    @BeforeEach
    void setUp() {
        projectId = UUID.randomUUID();
        when(projectSecurityService.canAccessProject(any(), any())).thenReturn(true);
    }

    @Test
    @DisplayName("GET /api/v1/projects requires authentication (returns 401 when anonymous)")
    void testListProjects_Unauthenticated() throws Exception {
        mockMvc.perform(get("/api/v1/projects"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("GET /api/v1/projects returns 403 for unauthorized role (FIELD_INSPECTOR)")
    @WithMockUser(roles = "FIELD_INSPECTOR")
    void testListProjects_ForbiddenRole() throws Exception {
        mockMvc.perform(get("/api/v1/projects"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("GET /api/v1/projects returns 200 OK for DISTRICT_REVIEWER")
    @WithMockUser(roles = "DISTRICT_REVIEWER")
    void testListProjects_Success() throws Exception {
        ProjectPageResponse<ProjectSummaryDto> pageResponse = new ProjectPageResponse<>(
                List.of(new ProjectSummaryDto(
                        projectId,
                        "MPLADS-001",
                        "Rural Water Tank",
                        "Sanitation",
                        "Varanasi",
                        "Uttar Pradesh",
                        "Kashi",
                        "Sadar",
                        new BigDecimal("2500000.00"),
                        new BigDecimal("2500000.00"),
                        new BigDecimal("1000000.00"),
                        new BigDecimal("50.00"),
                        "IN_PROGRESS",
                        LocalDate.of(2025, 1, 15),
                        LocalDate.of(2025, 2, 1),
                        LocalDate.of(2025, 8, 1),
                        25.3176,
                        82.9739,
                        null
                )),
                0,
                20,
                1,
                1,
                true,
                true
        );

        when(projectDossierService.listProjects(anyInt(), anyInt(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(pageResponse);

        mockMvc.perform(get("/api/v1/projects")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].workCode").value("MPLADS-001"));
    }

    @Test
    @DisplayName("GET /api/v1/projects/{id}/dossier returns 200 OK for RISK_ANALYST")
    @WithMockUser(roles = "RISK_ANALYST")
    void testGetProjectDossier_Success() throws Exception {
        ProjectMasterDto projectMaster = new ProjectMasterDto(
                projectId,
                "MPLADS-001",
                "Rural Water Tank",
                "Clean drinking water facility",
                "Sanitation",
                "Varanasi",
                "Uttar Pradesh",
                "Kashi",
                "Sadar",
                new LocationDto(25.3176, 82.9739, "GPS_VERIFIED"),
                new BigDecimal("2500000.00"),
                new BigDecimal("2500000.00"),
                new BigDecimal("1000000.00"),
                new BigDecimal("50.00"),
                "IN_PROGRESS",
                LocalDate.of(2025, 1, 15),
                LocalDate.of(2025, 2, 1),
                LocalDate.of(2025, 2, 10),
                LocalDate.of(2025, 8, 1),
                null,
                "Varanasi",
                "LOK_SABHA",
                "Hon. MP",
                "LOK_SABHA",
                "District Magistrate Varanasi",
                "UP Jal Nigam",
                OffsetDateTime.now(),
                OffsetDateTime.now()
        );

        ProjectFinancialsDto financials = new ProjectFinancialsDto(
                new BigDecimal("2500000.00"),
                new BigDecimal("2500000.00"),
                new BigDecimal("1000000.00"),
                new BigDecimal("50.00"),
                Collections.emptyList(),
                Collections.emptyList(),
                Collections.emptyList()
        );

        ProjectEvidenceDto evidence = new ProjectEvidenceDto(
                Collections.emptyList(),
                Collections.emptyList()
        );

        ProjectDossierDto dossier = new ProjectDossierDto(
                projectMaster,
                financials,
                Collections.emptyList(),
                Collections.emptyList(),
                Collections.emptyList(),
                evidence,
                null
        );

        when(projectDossierService.getProjectDossier(eq(projectId), any()))
                .thenReturn(dossier);

        mockMvc.perform(get("/api/v1/projects/" + projectId + "/dossier")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.project.workCode").value("MPLADS-001"))
                .andExpect(jsonPath("$.financials.sanctionedAmount").value(2500000.00));
    }

    @Test
    @DisplayName("GET /api/v1/projects/{id}/dossier returns 404 when project not found")
    @WithMockUser(roles = "NIRIKSHAN_ADMIN")
    void testGetProjectDossier_NotFound() throws Exception {
        when(projectDossierService.getProjectDossier(eq(projectId), any()))
                .thenThrow(new ProjectNotFoundException(projectId));

        mockMvc.perform(get("/api/v1/projects/" + projectId + "/dossier"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Not Found"));
    }

    @Test
    @DisplayName("GET /api/v1/projects/{id}/financials returns 200 OK")
    @WithMockUser(roles = "DISTRICT_REVIEWER")
    void testGetFinancials_Success() throws Exception {
        ProjectFinancialsDto financials = new ProjectFinancialsDto(
                new BigDecimal("5000000.00"),
                new BigDecimal("5000000.00"),
                new BigDecimal("1500000.00"),
                new BigDecimal("30.00"),
                Collections.emptyList(),
                Collections.emptyList(),
                Collections.emptyList()
        );

        when(projectDossierService.getProjectFinancials(eq(projectId), any())).thenReturn(financials);

        mockMvc.perform(get("/api/v1/projects/" + projectId + "/financials"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sanctionedAmount").value(5000000.00))
                .andExpect(jsonPath("$.cumulativeExpenditure").value(1500000.00));
    }
}
