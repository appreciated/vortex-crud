package com.github.appreciated.vortex_crud.core.service;

import com.github.appreciated.vortex_crud.core.config.model.RouteRenderer;

/**
 * Service for resolving navigation paths to route configurations.
 * Uses VortexCrudPathToRouteResolver internally for proper nested route handling.
 */
public interface VortexCrudPermissionResolutionService<ModelClass, FieldType, RepositoryType> {

    /**
     * Resolves a navigation path to the corresponding route renderer.
     * Handles nested routes and wildcards properly using VortexCrudPathToRouteResolver.
     *
     * @param path The navigation path (e.g., "projects-cards/123")
     * @return The resolved route renderer, or null if the path does not belong to a configured route
     * @throws IllegalStateException if the path starts with a configured route but does not match its children
     */
    RouteRenderer<?, ?, ?> resolveRouteForPath(String path);
}