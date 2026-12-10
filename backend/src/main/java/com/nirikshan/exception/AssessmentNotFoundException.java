package com.nirikshan.exception;

import java.util.UUID;

/**
 * Exception thrown when no assessment exists for a requested project.
 */
public class AssessmentNotFoundException extends RuntimeException {

    private final UUID projectId;

    public AssessmentNotFoundException(UUID projectId) {
        super("No assessment found for project ID: " + projectId);
        this.projectId = projectId;
    }

    public AssessmentNotFoundException(String message) {
        super(message);
        this.projectId = null;
    }

    public UUID getProjectId() {
        return projectId;
    }
}
