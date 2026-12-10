package com.nirikshan.repository;

import java.util.UUID;

/**
 * Lightweight projection record holding only the geographical scope of a Project.
 * Enables zero-overhead resource-level authorization checks without loading full entity aggregates
 * or traversing lazy relationships.
 */
public record ProjectGeographicScope(UUID id, String district, String state) {

    public ProjectGeographicScope {
        if (id == null) {
            throw new IllegalArgumentException("Project ID cannot be null in ProjectGeographicScope");
        }
    }
}
