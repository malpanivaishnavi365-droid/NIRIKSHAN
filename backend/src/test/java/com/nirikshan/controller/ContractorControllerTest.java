package com.nirikshan.controller;

import com.nirikshan.config.JwtRoleConverter;
import com.nirikshan.config.RestAccessDeniedHandler;
import com.nirikshan.config.RestAuthenticationEntryPoint;
import com.nirikshan.config.SecurityConfig;
import com.nirikshan.dto.ContractorDetailDto;
import com.nirikshan.exception.GlobalExceptionHandler;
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

import java.util.Collections;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = ContractorController.class)
@ActiveProfiles("test")
@Import({
        SecurityConfig.class,
        JwtRoleConverter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class ContractorControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ProjectDossierService projectDossierService;

    @MockBean(name = "projectSecurityService")
    private ProjectSecurityService projectSecurityService;

    private UUID contractorId;

    @BeforeEach
    void setUp() {
        contractorId = UUID.randomUUID();
    }

    @Test
    @DisplayName("GET /api/v1/contractors/{id} requires authentication")
    void testGetContractor_Unauthenticated() throws Exception {
        mockMvc.perform(get("/api/v1/contractors/" + contractorId))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("GET /api/v1/contractors/{id} returns 200 OK for RISK_ANALYST")
    @WithMockUser(roles = "RISK_ANALYST")
    void testGetContractor_Success() throws Exception {
        ContractorDetailDto dto = new ContractorDetailDto(
                contractorId,
                "National Infra Ltd",
                "CLASS_A",
                "UP PWD",
                3,
                Collections.emptyList(),
                Collections.emptyList()
        );

        when(projectDossierService.getContractorDetail(eq(contractorId), any())).thenReturn(dto);

        mockMvc.perform(get("/api/v1/contractors/" + contractorId)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(contractorId.toString()))
                .andExpect(jsonPath("$.reportedName").value("National Infra Ltd"))
                .andExpect(jsonPath("$.activeProjectsCount").value(3));
    }
}
