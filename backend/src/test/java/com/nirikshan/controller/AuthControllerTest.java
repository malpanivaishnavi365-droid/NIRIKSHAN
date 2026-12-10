package com.nirikshan.controller;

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
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = AuthController.class)
@ActiveProfiles("test")
@Import({
        SecurityConfig.class,
        JwtRoleConverter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ProjectSecurityService projectSecurityService;

    @Test
    void unauthenticatedCallerReceives401() throws Exception {
        mockMvc.perform(get("/auth/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void districtReviewerReceivesServerDerivedJurisdiction() throws Exception {
        when(projectSecurityService.resolveCallerScope(any()))
                .thenReturn(new ProjectSecurityService.UserGeographicScope(
                        false, "Uttar Pradesh", "Varanasi", "ROLE_DISTRICT_REVIEWER", true));

        mockMvc.perform(get("/auth/me")
                        .with(SecurityMockMvcRequestPostProcessors.jwt()
                                .jwt(j -> j.subject("usr-reviewer-varanasi")
                                        .claim("roles", List.of("DISTRICT_REVIEWER"))
                                        .claim("state", "Uttar Pradesh")
                                        .claim("district", "Varanasi"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("DISTRICT_REVIEWER"))
                .andExpect(jsonPath("$.district").value("Varanasi"))
                .andExpect(jsonPath("$.state").value("Uttar Pradesh"))
                .andExpect(jsonPath("$.nationwideAccess").value(false));
    }
}
