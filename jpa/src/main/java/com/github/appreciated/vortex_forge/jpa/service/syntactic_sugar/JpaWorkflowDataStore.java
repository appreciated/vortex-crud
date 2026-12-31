package com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar;

import com.github.appreciated.vortex_forge.core.entity.data_store.VortexTransactions;
import com.github.appreciated.vortex_forge.core.workflow.StateWorkflow;
import com.github.appreciated.vortex_forge.core.workflow.WorkflowDataStore;
import com.github.appreciated.vortex_forge.jpa.service.config.JpaRepositoryDataStore;

import java.util.function.Function;

public final class JpaWorkflowDataStore {
    private JpaWorkflowDataStore() {
    }

    public static <E, State> WorkflowDataStore<String, E, State> of(
            JpaRepositoryDataStore<E> dataStore, String stateField, Function<E, State> state,
            StateWorkflow<State, E> workflow, VortexTransactions transactions) {
        return WorkflowDataStore.<String, E, State>builder()
                .dataStore(dataStore)
                .id(dataStore::getId)
                .stateField(stateField)
                .state(state)
                .workflow(workflow)
                .transactions(transactions)
                .build();
    }
}
