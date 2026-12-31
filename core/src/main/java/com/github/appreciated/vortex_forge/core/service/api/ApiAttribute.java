package com.github.appreciated.vortex_forge.core.service.api;

import com.github.appreciated.vortex_forge.core.config.model.Field;

import java.util.List;

/**
 * A published field with everything needed to read, check and write its value.
 *
 * @param options allowed values of a select, otherwise empty
 */
public record ApiAttribute<ModelClass, FieldType, RepositoryType>(
        String name,
        ApiFieldType type,
        boolean readOnly,
        boolean required,
        FieldType key,
        Field<ModelClass, FieldType, RepositoryType> field,
        Class<?> modelType,
        List<String> options
) {
}
