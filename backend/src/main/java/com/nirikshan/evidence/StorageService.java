package com.nirikshan.evidence;

import java.io.InputStream;
import java.nio.file.Path;

/**
 * Storage abstraction decoupling physical byte persistence from business logic.
 * Supports local filesystem vault and future private object storage (S3/GCS/MinIO).
 */
public interface StorageService {

    /**
     * Stores an input stream under a normalized, path-traversal-safe relative path.
     *
     * @param relativePath Relative storage path (e.g. "projects/123/evidence/photo-456.jpg")
     * @param content File content stream
     * @return Absolute or resolved stored path
     */
    Path store(String relativePath, InputStream content);

    /**
     * Reads a stored file by relative path.
     */
    InputStream load(String relativePath);

    /**
     * Checks if a file exists in the vault.
     */
    boolean exists(String relativePath);

    /**
     * Deletes a stored file.
     */
    boolean delete(String relativePath);
}
