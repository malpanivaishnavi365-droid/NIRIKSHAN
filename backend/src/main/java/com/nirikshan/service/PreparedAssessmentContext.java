package com.nirikshan.service;

import com.nirikshan.client.dto.ProjectAssessmentRequest;
import com.nirikshan.entity.Project;

/**
 * Encapsulates the loaded aggregate root and the fully mapped AI request DTO
 * prepared within the read-only transaction.
 */
public record PreparedAssessmentContext(
        Project project,
        ProjectAssessmentRequest request
) {
    public PreparedAssessmentContext {
        if (project == null) {
            throw new IllegalArgumentException("Project aggregate must not be null");
        }
        if (request == null) {
            throw new IllegalArgumentException("ProjectAssessmentRequest must not be null");
        }
    }
}
