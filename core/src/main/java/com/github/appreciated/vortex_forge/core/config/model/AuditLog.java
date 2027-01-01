package com.github.appreciated.vortex_forge.core.config.model;

import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;
import lombok.Builder;
import lombok.Getter;
import lombok.NonNull;
import lombok.experimental.Accessors;

import java.util.function.Supplier;

/**
 * Table that records who changed which records, and when. Add {@link #of} to the {@code afterChange} hooks of every
 * datastore to observe. Entries are saved in the transaction of the change, so there is no change without an entry.
 * Queries that write directly are not recorded.
 * <p>
 * With multi-tenancy, the table needs a tenant datastore like all others.
 */
@Accessors(fluent = true)
@Getter
@Builder
public class AuditLog<ModelClass, FieldType, RepositoryType> {
    @NonNull
    private final DataStoreConfig<ModelClass, FieldType, RepositoryType> dataStoreConfig;
    /** Text that tells the observed datastores apart. */
    @NonNull
    private final FieldType tableField;
    /** Text with the ID of the record. Index it together with {@link #tableField}. */
    @NonNull
    private final FieldType recordField;
    /** Text with the {@link RecordChange.Type}. */
    @NonNull
    private final FieldType typeField;
    /** Long text with the old and new values as JSON. */
    @NonNull
    private final FieldType changesField;
    @NonNull
    private final FieldType timeField;
    /** Who made the change, empty for changes by the application itself. Configure a reference to show a name. */
    @NonNull
    private final FieldType userField;
    /** The value for {@link #userField}, usually {@code currentUser::id}, or null if nobody is signed in. */
    @NonNull
    private final Supplier<?> user;
    /** Optional text with the title of the API key, empty for changes in the application itself. Needs {@link #apiKey}. */
    private final FieldType apiKeyField;
    /** The value for {@link #apiKeyField}, usually {@code currentUser::apiKey}. */
    private final Supplier<String> apiKey;
    @NonNull
    private final ReflectionService<FieldType> reflectionService;

    /**
     * Records the changes of a datastore and shows them in its forms.
     *
     * @param table a name that stays the same, because existing entries are found by it
     */
    public <Observed> RecordHistory<Observed> of(String table) {
        if ((apiKeyField == null) != (apiKey == null)) {
            throw new IllegalStateException("The audit log needs both apiKeyField and apiKey, or none of them");
        }
        return new RecordHistory<>(this, table);
    }
}
