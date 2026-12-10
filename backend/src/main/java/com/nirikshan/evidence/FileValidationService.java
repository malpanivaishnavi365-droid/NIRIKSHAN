package com.nirikshan.evidence;

import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.List;

/**
 * Validates uploaded evidence documents and photographs.
 *
 * Enforces:
 * 1. File size limits (maximum 25 MB).
 * 2. Magic bytes signature verification (JPEG, PNG, PDF) to prevent MIME-spoofing.
 * 3. Filename normalization (strips path separators, control characters).
 * 4. Cryptographic SHA-256 digest computation for evidence integrity.
 */
@Service
public class FileValidationService {

    public static final long MAX_FILE_SIZE_BYTES = 25 * 1024 * 1024; // 25 MB

    private static final byte[] PDF_MAGIC = new byte[]{0x25, 0x50, 0x44, 0x46}; // %PDF
    private static final byte[] JPEG_MAGIC = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] PNG_MAGIC = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47};

    private static final List<String> ALLOWED_EXTENSIONS = List.of("pdf", "jpg", "jpeg", "png");

    public record ValidationResult(
            boolean isValid,
            String detectedFormat,
            String sha256Digest,
            long sizeBytes,
            String sanitizedFilename,
            String errorMessage
    ) {}

    public ValidationResult validate(String originalFilename, byte[] fileBytes) {
        if (fileBytes == null || fileBytes.length == 0) {
            return new ValidationResult(false, "UNKNOWN", null, 0, null, "File is empty");
        }

        if (fileBytes.length > MAX_FILE_SIZE_BYTES) {
            return new ValidationResult(false, "UNKNOWN", null, fileBytes.length, null,
                    "File size " + fileBytes.length + " bytes exceeds limit of " + MAX_FILE_SIZE_BYTES + " bytes");
        }

        String sanitizedName = sanitizeFilename(originalFilename);
        String ext = getFileExtension(sanitizedName);

        if (!ALLOWED_EXTENSIONS.contains(ext.toLowerCase())) {
            return new ValidationResult(false, "UNKNOWN", null, fileBytes.length, sanitizedName,
                    "Extension ." + ext + " is not permitted. Allowed: " + ALLOWED_EXTENSIONS);
        }

        String detectedFormat = detectFormatByMagicBytes(fileBytes);
        if ("UNKNOWN".equals(detectedFormat)) {
            return new ValidationResult(false, "UNKNOWN", null, fileBytes.length, sanitizedName,
                    "File content magic bytes do not match expected format for " + ext);
        }

        String sha256 = computeSha256(fileBytes);

        return new ValidationResult(true, detectedFormat, sha256, fileBytes.length, sanitizedName, null);
    }

    public String sanitizeFilename(String filename) {
        if (filename == null || filename.isBlank()) {
            return "unnamed_evidence.bin";
        }
        // Extract base name without path segments
        String name = filename.replace("\\", "/");
        int lastSlash = name.lastIndexOf('/');
        if (lastSlash >= 0) {
            name = name.substring(lastSlash + 1);
        }
        // Remove non-alphanumeric except dot, underscore, dash
        name = name.replaceAll("[^a-zA-Z0-9._-]", "_");
        return name.isBlank() ? "unnamed_evidence.bin" : name;
    }

    private String getFileExtension(String filename) {
        int dot = filename.lastIndexOf('.');
        return (dot >= 0 && dot < filename.length() - 1) ? filename.substring(dot + 1) : "";
    }

    private String detectFormatByMagicBytes(byte[] bytes) {
        if (bytes.length >= 4 && Arrays.equals(Arrays.copyOfRange(bytes, 0, 4), PDF_MAGIC)) {
            return "PDF";
        }
        if (bytes.length >= 3 && Arrays.equals(Arrays.copyOfRange(bytes, 0, 3), JPEG_MAGIC)) {
            return "JPEG";
        }
        if (bytes.length >= 4 && Arrays.equals(Arrays.copyOfRange(bytes, 0, 4), PNG_MAGIC)) {
            return "PNG";
        }
        return "UNKNOWN";
    }

    private String computeSha256(byte[] bytes) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(bytes);
            StringBuilder hex = new StringBuilder();
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm missing", e);
        }
    }
}
