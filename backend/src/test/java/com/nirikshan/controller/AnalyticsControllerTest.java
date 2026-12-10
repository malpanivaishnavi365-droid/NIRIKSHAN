package com.nirikshan.controller;

import com.nirikshan.config.JwtRoleConverter;
import com.nirikshan.config.RestAccessDeniedHandler;
import com.nirikshan.config.RestAuthenticationEntryPoint;
import com.nirikshan.config.SecurityConfig;
import com.nirikshan.dto.AnalyticsSummaryDto;
import com.nirikshan.dto.DistrictAnalyticsDto;
import com.nirikshan.exception.GlobalExceptionHandler;
import com.nirikshan.security.ProjectSecurityService;
import com.nirikshan.service.ProjectDossierService;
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
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = AnalyticsController.class)
@ActiveProfiles("test")
@Import({
        SecurityConfig.class,
        JwtRoleConverter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class AnalyticsControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ProjectDossierService projectDossierService;

    @MockBean(name = "projectSecurityService")
    private ProjectSecurityService projectSecurityService;

    @Test
    @DisplayName("GET /api/v1/analytics/summary returns 200 OK for NIRIKSHAN_ADMIN")
    @WithMockUser(roles = "NIRIKSHAN_ADMIN")
    void testGetSummary_Success() throws Exception {
        DistrictAnalyticsDto district = new DistrictAnalyticsDto(
                "Varanasi",
                "Uttar Pradesh",
                20L,
                new BigDecimal("50000000.00"),
                new BigDecimal("35000000.00"),
                5L,
                10L,
                5L,
                0L,
                0.89
        );

        AnalyticsSummaryDto summary = new AnalyticsSummaryDto(
                50L,
                new BigDecimal("125000000.00"),
                new BigDecimal("85000000.00"),
                65.5,
                Map.of("HIGH", 5L, "MODERATE", 10L, "LOW", 5L),
                Map.of("COMPLETE_EVALUATION", 20L),
                Map.of("ROADS", 30L),
                List.of(district)
        );

        when(projectDossierService.getAnalyticsSummary(any())).thenReturn(summary);

        mockMvc.perform(get("/api/v1/analytics/summary")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalProjects").value(50))
                .andExpect(jsonPath("$.averagePhysicalProgressPct").value(65.5))
                .andExpect(jsonPath("$.riskDistribution.HIGH").value(5));
    }

    @Test
    @DisplayName("GET /api/v1/analytics/districts returns 200 OK for RISK_ANALYST")
    @WithMockUser(roles = "RISK_ANALYST")
    void testGetDistricts_Success() throws Exception {
        DistrictAnalyticsDto district = new DistrictAnalyticsDto(
                "Varanasi",
                "Uttar Pradesh",
                20L,
                new BigDecimal("50000000.00"),
                new BigDecimal("35000000.00"),
                5L,
                10L,
                5L,
                0L,
                0.89
        );

        AnalyticsSummaryDto summary = new AnalyticsSummaryDto(
                20L,
                new BigDecimal("50000000.00"),
                new BigDecimal("35000000.00"),
                70.0,
                Map.of("HIGH", 5L),
                Map.of("COMPLETE_EVALUATION", 20L),
                Map.of("ROADS", 20L),
                List.of(district)
        );

        when(projectDossierService.getAnalyticsSummary(any())).thenReturn(summary);

        mockMvc.perform(get("/api/v1/analytics/districts")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].district").value("Varanasi"))
                .andExpect(jsonPath("$[0].totalProjects").value(20));
    }
}
