package com.github.appreciated.vortex_forge.core.config.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.Singular;
import lombok.experimental.Accessors;

import java.util.ArrayList;
import java.util.List;

/**
 * Container for all hooks associated with a specific entity type.
 * Provides methods to register and retrieve hooks for different operations.
 *
 * @param <ModelClass> The entity type
 */
@Accessors(fluent = true)
@Getter
@Builder
@AllArgsConstructor
public class DataStoreHooks<ModelClass> {
    @Singular
    private List<DataStoreHook<ModelClass>> beforeCreates;
    @Singular
    private List<DataStoreHook<ModelClass>> afterCreates;
    @Singular
    private List<DataStoreHook<ModelClass>> beforeUpdates;
    @Singular
    private List<DataStoreHook<ModelClass>> afterUpdates;
    @Singular
    private List<DataStoreHook<ModelClass>> beforeDeletes;
    @Singular
    private List<DataStoreHook<ModelClass>> afterDeletes;
    @Singular
    private List<DataStoreHook<ModelClass>> afterReads;
    /**
     * Run after the other hooks for every change that was saved, with the values before and after it. The datastore
     * reads both from the database, but only if there is such a hook.
     */
    @Singular
    private List<RecordChangeHook<ModelClass>> afterChanges;

    public DataStoreHooks() {
        this.beforeCreates = new ArrayList<>();
        this.afterCreates = new ArrayList<>();
        this.beforeUpdates = new ArrayList<>();
        this.afterUpdates = new ArrayList<>();
        this.beforeDeletes = new ArrayList<>();
        this.afterDeletes = new ArrayList<>();
        this.afterReads = new ArrayList<>();
        this.afterChanges = new ArrayList<>();
    }

    /** Called by datastores. Saving a record without changing it is not a change. */
    public void changed(RecordChange<ModelClass> change) {
        if (change.type() != RecordChange.Type.UPDATED || !change.changedFields().isEmpty()) {
            afterChanges.forEach(hook -> hook.execute(change));
        }
    }

    /** The history these hooks write to, or null. */
    @SuppressWarnings("unchecked")
    public RecordHistory<ModelClass> history() {
        return (RecordHistory<ModelClass>) afterChanges.stream().filter(RecordHistory.class::isInstance).findFirst().orElse(null);
    }
}
