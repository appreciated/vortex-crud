package com.github.appreciated.vortex_crud.core.service;

import com.github.appreciated.vortex_crud.core.config.model.Application;

public interface VortexCrudConfigurationProvider<ModelClass, FieldType, RepositoryType> {
    /** Called once at startup. Values that depend on the user or the time belong into callbacks. */
    Application<ModelClass, FieldType, RepositoryType> get();
}
