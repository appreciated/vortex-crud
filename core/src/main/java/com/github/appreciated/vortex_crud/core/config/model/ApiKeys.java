package com.github.appreciated.vortex_crud.core.config.model;

/**
 * Table with the keys that users can use instead of their password for the API, but not for the login view.
 *
 * @param userField refers to the owner of the key
 * @param hashField holds the hashed key, because the key itself is never stored
 */
public record ApiKeys<ModelClass, FieldType, RepositoryType>(
        DataStoreConfig<ModelClass, FieldType, RepositoryType> dataStoreConfig,
        FieldType userField,
        FieldType hashField
) {
}
