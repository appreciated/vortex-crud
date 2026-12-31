package com.github.appreciated.vortex_forge.core.config.model;

import java.util.Map;

/**
 * Route type that has multiple named children.
 */
public interface RouteRendererMultipleChildren<ModelClass, FieldType, RepositoryType> extends RouteRenderer<ModelClass, FieldType, RepositoryType> {
    Map<String, RouteRenderer<ModelClass, FieldType, RepositoryType>> routes();

    /**
     * When true, navigating into this route or any of its descendants switches the left sidebar
     * to a scoped menu with a back link, the current record's title, and this route's child routes.
     */
    default boolean scopedSidebar() {
        return false;
    }
}
