package com.github.appreciated.vortex_forge.core.ui.factories.route.list;

import com.github.appreciated.vortex_forge.core.entity.VortexDataStoreUtilStrategy;
import com.github.appreciated.vortex_forge.core.service.VortexConfigService;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.functions.ReferenceFieldValueStrategy;
import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_forge.core.config.model.RouteRenderer;
import org.springframework.stereotype.Service;

import java.util.HashMap;

/**
 * Standard factory implementation for creating {@link VortexListColumnCallback}'s.
 * It initializes and provides the appropriate renderer based on the ItemRendererConfig configuration.
 */

@Service
public class DefaultListColumnCallbackRegistry<ModelClass, FieldType, RepositoryType> implements VortexListColumnCallbackRegistry<ModelClass, FieldType, RepositoryType> {

    private final HashMap<String, VortexListColumnCallback<ModelClass, FieldType, RepositoryType>> callbacks = new HashMap<>();

    public DefaultListColumnCallbackRegistry(ReflectionService<FieldType> reflectionService,
                                             ReferenceFieldValueStrategy references,
                                             VortexDataStoreUtilStrategy dataStoreUtil,
                                             VortexConfigService<ModelClass, FieldType, RepositoryType> configService) {
        callbacks.put("default", new DefaultListColumnImplCallback<>(reflectionService, references, dataStoreUtil, configService));
    }

    @Override
    public VortexListColumnCallback<ModelClass, FieldType, RepositoryType> getCallback(RouteRenderer<ModelClass, FieldType, RepositoryType> config) {
        return callbacks.get("default");
    }

    @Override
    public void addCallback(String key, VortexListColumnCallback<ModelClass, FieldType, RepositoryType> factory) {
        callbacks.put(key, factory);
    }
}
