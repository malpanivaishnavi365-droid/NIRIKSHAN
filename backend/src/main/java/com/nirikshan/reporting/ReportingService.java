package com.nirikshan.reporting;

import com.nirikshan.audit.AuditService;
import com.nirikshan.dto.ProjectSummaryDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

/**
 * Service for generating safe, evidence-linked reports and CSV exports.
 *
 * SECURITY DEFENSE: Prevents CSV Formula Injection (CWE-1236) by neutralizing
 * characters (=, +, -, @, tab, return) that could execute commands when opened in spreadsheet software.
 */
@Service
public class ReportingService {

    private static final Logger log = LoggerFactory.getLogger(ReportingService.class);
    private final AuditService auditService;

    @Autowired
    public ReportingService(AuditService auditService) {
        this.auditService = auditService;
    }

    public byte[] generateProjectSummaryCsv(
            List<ProjectSummaryDto> projects,
            String actorId,
            String actorRole,
            String correlationId) {

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (PrintWriter writer = new PrintWriter(out, true, StandardCharsets.UTF_8)) {
            // Write CSV Header
            writer.println("Work Code,Title,District,State,Category,Sanctioned Amount,Cumulative Expenditure,Physical Progress %,Status");

            for (ProjectSummaryDto p : projects) {
                writer.print(escapeCsvField(p.workCode()));
                writer.print(",");
                writer.print(escapeCsvField(p.title()));
                writer.print(",");
                writer.print(escapeCsvField(p.district()));
                writer.print(",");
                writer.print(escapeCsvField(p.state()));
                writer.print(",");
                writer.print(escapeCsvField(p.workCategory()));
                writer.print(",");
                writer.print(p.sanctionedAmount() != null ? p.sanctionedAmount() : 0.0);
                writer.print(",");
                writer.print(p.cumulativeExpenditure() != null ? p.cumulativeExpenditure() : 0.0);
                writer.print(",");
                writer.print(p.reportedPhysicalProgressPct() != null ? p.reportedPhysicalProgressPct() : 0.0);
                writer.print(",");
                writer.print(escapeCsvField(p.status()));
                writer.println();
            }
        }

        // Record Audit Event for sensitive data export
        auditService.recordEvent(
                actorId,
                actorRole,
                null,
                null,
                "EXPORT_PROJECT_CSV",
                "ProjectReport",
                "EXPORT_COUNT_" + projects.size(),
                correlationId,
                "SUCCESS",
                "Exported " + projects.size() + " projects to CSV"
        );

        log.info("CSV_REPORT_EXPORTED: actor={}, recordCount={}, correlationId={}",
                actorId, projects.size(), correlationId);

        return out.toByteArray();
    }

    /**
     * Neutralizes spreadsheet formula injection vulnerabilities.
     */
    public String escapeCsvField(String field) {
        if (field == null) {
            return "\"\"";
        }
        String sanitized = field.trim();
        // If field starts with formula trigger characters, prefix with single quote
        if (sanitized.startsWith("=") || sanitized.startsWith("+") ||
            sanitized.startsWith("-") || sanitized.startsWith("@") ||
            sanitized.startsWith("\t") || sanitized.startsWith("\r")) {
            sanitized = "'" + sanitized;
        }
        // Escape quotes
        sanitized = sanitized.replace("\"", "\"\"");
        return "\"" + sanitized + "\"";
    }
}
