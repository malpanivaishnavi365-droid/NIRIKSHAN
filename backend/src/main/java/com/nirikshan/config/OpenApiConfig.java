package com.nirikshan.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("NIRIKSHAN Core Backend API")
                        .version("0.1.0-SNAPSHOT")
                        .description("API Documentation for NIRIKSHAN: AI-Powered MPLADS Project Risk Analysis & Evidence Intelligence System. " +
                                "Complements eSAKSHI for human field verification prioritization.")
                        .contact(new Contact()
                                .name("NIRIKSHAN Technical Architecture Team")
                                .url("https://github.com/nirikshan/nirikshan"))
                        .license(new License()
                                .name("Government of India / Open Governance Decision Support")));
    }
}
