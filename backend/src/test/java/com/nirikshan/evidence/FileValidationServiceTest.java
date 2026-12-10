package com.nirikshan.evidence;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class FileValidationServiceTest {

    private FileValidationService validationService;

    @BeforeEach
    void setUp() {
        validationService = new FileValidationService();
    }

    @Test
    @DisplayName("Valid PDF with magic bytes should pass validation")
    void testValidPdf() {
        byte[] pdfBytes = "%PDF-1.4 test document content".getBytes(StandardCharsets.UTF_8);
        FileValidationService.ValidationResult result = validationService.validate("report.pdf", pdfBytes);

        assertTrue(result.isValid());
        assertEquals("PDF", result.detectedFormat());
        assertEquals("report.pdf", result.sanitizedFilename());
        assertNotNull(result.sha256Digest());
        assertEquals(64, result.sha256Digest().length());
    }

    @Test
    @DisplayName("Valid JPEG with magic bytes should pass validation")
    void testValidJpeg() {
        byte[] jpegBytes = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10};
        FileValidationService.ValidationResult result = validationService.validate("site_photo.jpg", jpegBytes);

        assertTrue(result.isValid());
        assertEquals("JPEG", result.detectedFormat());
    }

    @Test
    @DisplayName("Valid PNG with magic bytes should pass validation")
    void testValidPng() {
        byte[] pngBytes = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
        FileValidationService.ValidationResult result = validationService.validate("blueprint.png", pngBytes);

        assertTrue(result.isValid());
        assertEquals("PNG", result.detectedFormat());
    }

    @Test
    @DisplayName("Extension mismatch or spoofed content should be rejected")
    void testMimeSpoofingRejected() {
        byte[] fakeBytes = "MZ this is an executable not a pdf".getBytes(StandardCharsets.UTF_8);
        FileValidationService.ValidationResult result = validationService.validate("malware.pdf", fakeBytes);

        assertFalse(result.isValid());
        assertEquals("UNKNOWN", result.detectedFormat());
    }

    @Test
    @DisplayName("Filename sanitization should strip path traversal sequences")
    void testSanitizeFilename() {
        String clean = validationService.sanitizeFilename("../../etc/passwd");
        assertFalse(clean.contains("/"));
        assertFalse(clean.contains(".."));
        assertEquals("passwd", clean);
    }

    @Test
    @DisplayName("Empty file should be rejected")
    void testEmptyFileRejected() {
        FileValidationService.ValidationResult result = validationService.validate("empty.pdf", new byte[0]);
        assertFalse(result.isValid());
    }
}
