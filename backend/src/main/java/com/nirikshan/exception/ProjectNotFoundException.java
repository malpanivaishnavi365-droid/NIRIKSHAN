package com.nirikshan.exception;

import java.util.UUID;

/**
 * Exception thrown when a requested project cannot be found by its identifier.
 */
public class ProjectNotFoundException extends RuntimeException {

    private final UUID projectId;

    public ProjectNotFoundException(UUID projectId) {
        super("Project not found with ID: " + projectId);
        this.projectId = projectId;
    }

    public ProjectNotFoundException(String message) {
        super(message);
        this.projectId = null;
    }

    public UUID getProjectId() {
        return projectId;
    }
}
