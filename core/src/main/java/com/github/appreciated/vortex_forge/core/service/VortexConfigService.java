package com.github.appreciated.vortex_forge.core.service;

import com.github.appreciated.vortex_forge.core.config.model.Application;

/**
 * Service for loading and providing access to the vortex-forge configuration.
 * Reads configuration from a resource file and offers methods to retrieve route and application settings.
 */

public interface VortexConfigService<ModelClass, FieldType, RepositoryType> {

    Application<ModelClass, FieldType, RepositoryType> configuration();

    String applicationName();

}
