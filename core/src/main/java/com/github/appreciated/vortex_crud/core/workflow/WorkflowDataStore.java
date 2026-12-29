package com.github.appreciated.vortex_crud.core.workflow;

import com.github.appreciated.vortex_crud.core.annotation.UsesI18nKeys;
import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudTransactions;
import lombok.Builder;
import lombok.NonNull;
import lombok.experimental.Delegate;

import java.util.Objects;
import java.util.function.Function;

/**
 * Enforces a {@link StateWorkflow} on every update of the wrapped datastore. Configure it as the
 * {@code dataStoreInstance}, so forms, actions and boards share the workflow without knowing about it.
 * <p>
 * The write and the transition's actions run in one transaction. The wrapped datastore must support
 * {@link VortexCrudDataStore#updateRecordByIdIfUnchanged}. Inserts and deletes are not transitions.
 */
@UsesI18nKeys({"kanban.transition-not-allowed", "workflow.changed", "workflow.unknown-rule"})
public final class WorkflowDataStore<FieldType, ModelClass, State> implements VortexCrudDataStore<FieldType, ModelClass> {

    private interface Enforced<FieldType, ModelClass> {
        void updateRecord(ModelClass entity);

        void updateRecordById(ModelClass entity);

        boolean updateRecordByIdIfUnchanged(ModelClass entity, FieldType field, Object expectedValue);

        boolean supportsConditionalUpdate(FieldType field);

        boolean isTransitionAllowed(FieldType field, Object from, Object to);
    }

    @NonNull
    @Delegate(excludes = Enforced.class)
    private final VortexCrudDataStore<FieldType, ModelClass> dataStore;
    @NonNull
    private final Function<ModelClass, ?> id;
    @NonNull
    private final FieldType stateField;
    @NonNull
    private final Function<ModelClass, State> state;
    @NonNull
    private final StateWorkflow<State, ModelClass> workflow;
    @NonNull
    private final VortexCrudTransactions transactions;

    @Builder
    private WorkflowDataStore(@NonNull VortexCrudDataStore<FieldType, ModelClass> dataStore,
                              @NonNull Function<ModelClass, ?> id, @NonNull FieldType stateField,
                              @NonNull Function<ModelClass, State> state, @NonNull StateWorkflow<State, ModelClass> workflow,
                              @NonNull VortexCrudTransactions transactions) {
        if (!dataStore.supportsConditionalUpdate(stateField)) {
            throw new IllegalArgumentException("Workflow on field " + stateField + " requires conditional updates, but "
                    + dataStore.getClass().getSimpleName() + " does not support them for this field");
        }
        this.dataStore = dataStore;
        this.id = id;
        this.stateField = stateField;
        this.state = state;
        this.workflow = workflow;
        this.transactions = transactions;
    }

    @Override
    public boolean supportsConditionalUpdate(FieldType field) {
        return stateField.equals(field);
    }

    @Override
    @SuppressWarnings("unchecked")
    public boolean isTransitionAllowed(FieldType field, Object from, Object to) {
        if (!stateField.equals(field)) {
            return true;
        }
        try {
            return workflow.isTransitionAllowed((State) from, (State) to);
        } catch (ClassCastException mismatch) {
            throw new IllegalStateException("Workflow on field '" + stateField
                    + "' received an incompatible state value (" + typeOf(from) + " -> " + typeOf(to) + ")", mismatch);
        }
    }

    @Override
    public void updateRecord(ModelClass entity) {
        updateRecordById(entity);
    }

    @Override
    public void updateRecordById(ModelClass entity) {
        transactions.executeWithoutResult(() -> {
            ModelClass current = dataStore.getRecordById(id.apply(entity));
            if (current == null || !save(entity, state.apply(current))) {
                throw conflict();
            }
        });
    }

    /** Supports only the state field, because the wrapped datastore can guard a single field per write. */
    @Override
    @SuppressWarnings("unchecked")
    public boolean updateRecordByIdIfUnchanged(ModelClass entity, FieldType field, Object expectedValue) {
        if (!stateField.equals(field)) {
            throw new UnsupportedOperationException("A workflow datastore only supports conditional updates on " + stateField);
        }
        return transactions.execute(() -> {
            try {
                return save(entity, (State) expectedValue);
            } catch (ClassCastException mismatch) {
                throw new IllegalStateException("Workflow on field '" + stateField
                        + "' received an incompatible expected state value (" + typeOf(expectedValue) + ")", mismatch);
            }
        });
    }

    private static String typeOf(Object value) {
        return value == null ? "null" : value.getClass().getSimpleName();
    }

    private boolean save(ModelClass entity, State from) {
        State to = state.apply(entity);
        return workflow.apply(from, to, entity, () -> {
            if (!dataStore.updateRecordByIdIfUnchanged(entity, stateField, from)) {
                return false;
            }
            // Datastores may write only modified fields. A stale record then looks like a transition that is never stored.
            if (!Objects.equals(from, to) && !Objects.equals(to, state.apply(dataStore.getRecordById(id.apply(entity))))) {
                throw conflict();
            }
            return true;
        });
    }

    private HookValidationException conflict() {
        return HookValidationException.forFieldKey(stateField, "workflow.changed");
    }
}
