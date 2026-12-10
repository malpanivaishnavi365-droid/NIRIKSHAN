package com.nirikshan.reporting;

import com.nirikshan.audit.AuditService;
import com.nirikshan.dto.ProjectSummaryDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ReportingServiceTest {

    private ReportingService reportingService;

    @BeforeEach
    void setUp() {
        reportingService = new ReportingService(new AuditService());
    }

    @Test
    @DisplayName("Formula injection characters are neutralized with single quote")
    void testFormulaInjectionNeutralized() {
        assertEquals("\"'=cmd|' /C calc'!A0\"", reportingService.escapeCsvField("=cmd|' /C calc'!A0"));
        assertEquals("\"'+2+5+cmd\"", reportingService.escapeCsvField("+2+5+cmd"));
        assertEquals("\"'-5+6\"", reportingService.escapeCsvField("-5+6"));
        assertEquals("\"'@SUM(A1:A10)\"", reportingService.escapeCsvField("@SUM(A1:A10)"));
    }

    @Test
    @DisplayName("Project summary CSV export produces valid UTF-8 CSV content")
    void testGenerateProjectSummaryCsv() {
        ProjectSummaryDto p = new ProjectSummaryDto(
                UUID.randomUUID(),
                "MPLADS-2024-UP-001",
                "Construction of CC Road",
                "ROADS",
                "Varanasi",
                "Uttar Pradesh",
                null, null,
                BigDecimal.valueOf(5000000),
                BigDecimal.valueOf(5000000),
                BigDecimal.valueOf(4200000),
                BigDecimal.valueOf(40.0),
                "IN_PROGRESS",
                null, null, null, null, null, null
        );

        byte[] csv = reportingService.generateProjectSummaryCsv(
                List.of(p), "test-analyst", "ROLE_RISK_ANALYST", UUID.randomUUID().toString()
        );

        String csvString = new String(csv, StandardCharsets.UTF_8);
        assertTrue(csvString.contains("Work Code,Title,District"));
        assertTrue(csvString.contains("MPLADS-2024-UP-001"));
        assertTrue(csvString.contains("Construction of CC Road"));
    }
}
