package com.github.appreciated.vortex_crud.core.service.api;

import com.github.appreciated.vortex_crud.core.config.model.Field;

/** A published field with everything needed to read, check and write its value. */
public record ApiAttribute<ModelClass, FieldType, RepositoryType>(
        String name,
        ApiFieldType type,
        boolean readOnly,
        FieldType key,
        Field<ModelClass, FieldType, RepositoryType> field,
        Class<?> modelType
) {
}
