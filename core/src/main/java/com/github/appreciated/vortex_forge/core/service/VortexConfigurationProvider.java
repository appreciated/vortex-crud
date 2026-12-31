package com.github.appreciated.vortex_forge.core.service;

import com.github.appreciated.vortex_forge.core.config.model.Application;

public interface VortexConfigurationProvider<ModelClass, FieldType, RepositoryType> {
    /** Called once at startup. Values that depend on the user or the time belong into callbacks. */
    Application<ModelClass, FieldType, RepositoryType> get();
}
