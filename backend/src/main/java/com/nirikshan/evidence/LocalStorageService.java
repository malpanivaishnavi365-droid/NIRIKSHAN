package com.nirikshan.evidence;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;

/**
 * Local filesystem implementation of StorageService.
 * Enforces strict path normalization to prevent directory traversal attacks.
 */
@Service
public class LocalStorageService implements StorageService {

    private final Path rootLocation;

    public LocalStorageService(@Value("${nirikshan.evidence-vault.base-path:/tmp/nirikshan/evidence}") String basePath) {
        this.rootLocation = Paths.get(basePath).toAbsolutePath().normalize();
    }

    @Override
    public Path store(String relativePath, InputStream content) {
        try {
            Path destinationFile = rootLocation.resolve(Paths.get(relativePath)).normalize().toAbsolutePath();

            // Strict security check against path traversal
            if (!destinationFile.startsWith(rootLocation)) {
                throw new SecurityException("Cannot store file outside current storage directory: " + relativePath);
            }

            Files.createDirectories(destinationFile.getParent());
            Files.copy(content, destinationFile, StandardCopyOption.REPLACE_EXISTING);
            return destinationFile;
        } catch (IOException e) {
            throw new RuntimeException("Failed to store file: " + relativePath, e);
        }
    }

    @Override
    public InputStream load(String relativePath) {
        try {
            Path file = rootLocation.resolve(Paths.get(relativePath)).normalize().toAbsolutePath();
            if (!file.startsWith(rootLocation) || !Files.exists(file)) {
                throw new SecurityException("File not found or access denied: " + relativePath);
            }
            return Files.newInputStream(file);
        } catch (IOException e) {
            throw new RuntimeException("Failed to read file: " + relativePath, e);
        }
    }

    @Override
    public boolean exists(String relativePath) {
        Path file = rootLocation.resolve(Paths.get(relativePath)).normalize().toAbsolutePath();
        return file.startsWith(rootLocation) && Files.exists(file);
    }

    @Override
    public boolean delete(String relativePath) {
        try {
            Path file = rootLocation.resolve(Paths.get(relativePath)).normalize().toAbsolutePath();
            if (file.startsWith(rootLocation) && Files.exists(file)) {
                return Files.deleteIfExists(file);
            }
            return false;
        } catch (IOException e) {
            throw new RuntimeException("Failed to delete file: " + relativePath, e);
        }
    }

    public Path getRootLocation() {
        return rootLocation;
    }
}
