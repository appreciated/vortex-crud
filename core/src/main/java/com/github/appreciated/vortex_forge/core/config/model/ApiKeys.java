package com.github.appreciated.vortex_forge.core.config.model;

import com.github.appreciated.vortex_forge.core.annotation.UsesI18nKeys;

/**
 * Table with the keys that API clients sign in with. They have the roles of their owner, but don't work in the login view.
 *
 * @param userField    holds the ID of the owner
 * @param hashField    holds the hashed key, because the key itself is never stored
 * @param titleField   tells the owner what the key is for
 * @param createdField holds the time of the creation
 */
@UsesI18nKeys({"api-keys.title", "api-keys.description", "api-keys.create", "api-keys.new-key", "api-keys.shown-once", "api-keys.done",
        "api-keys.labels.title", "api-keys.labels.created", "button.create.title", "button.cancel.title", "button.delete.title"})
public record ApiKeys<ModelClass, FieldType, RepositoryType>(
        DataStoreConfig<ModelClass, FieldType, RepositoryType> dataStoreConfig,
        FieldType userField,
        FieldType hashField,
        FieldType titleField,
        FieldType createdField
) {
}
