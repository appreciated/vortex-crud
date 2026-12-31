package com.github.appreciated.vortex_forge.core.ui.factories.route.list;

import com.github.appreciated.vortex_forge.core.config.model.RouteRenderer;

/**
 * Interface for factories that create view containers for different route configurations.
 * Implementations should provide methods for generating components based on RouteConfig.
 */

public interface VortexListColumnCallbackRegistry<ModelClass, FieldType, RepositoryType> {
    VortexListColumnCallback<ModelClass, FieldType, RepositoryType> getCallback(RouteRenderer<ModelClass, FieldType, RepositoryType> config);

    void addCallback(String key, VortexListColumnCallback<ModelClass, FieldType, RepositoryType> factory);
}
