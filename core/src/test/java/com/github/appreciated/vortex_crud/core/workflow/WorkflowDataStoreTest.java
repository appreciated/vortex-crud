package com.github.appreciated.vortex_crud.core.workflow;

import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudTransactions;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class WorkflowDataStoreTest {

    @Test
    void rejectsConfigurationWhenTheDatastoreCannotGuardTheStateUpdate() {
        VortexCrudDataStore<String, String> store = mock();
        var builder = WorkflowDataStore.<String, String, String>builder()
                .dataStore(store)
                .id(record -> record)
                .stateField("status")
                .state(record -> record)
                .workflow(StateWorkflow.<String, String>builder().build())
                .transactions(mock(VortexCrudTransactions.class));

        var failure = assertThrows(IllegalArgumentException.class, builder::build);
        assertTrue(failure.getMessage().contains("Workflow on field status requires conditional updates"));
    }

    @Test
    void rejectsIncompatibleRuntimeStateTypeWithDescriptiveError() {
        VortexCrudDataStore<String, String> store = mock();
        when(store.supportsConditionalUpdate("status")).thenReturn(true);
        StateWorkflow<String, String> workflow = StateWorkflow.<String, String>builder()
                .transitionsWhen((from, to) -> from.startsWith("o") && to.startsWith("d"), rule -> {})
                .build();
        var workflowStore = WorkflowDataStore.<String, String, String>builder()
                .dataStore(store)
                .id(record -> record)
                .stateField("status")
                .state(record -> record)
                .workflow(workflow)
                .transactions(mock(VortexCrudTransactions.class))
                .build();

        IllegalStateException failure = assertThrows(IllegalStateException.class,
                () -> workflowStore.isTransitionAllowed("status", 42, "done"));
        assertTrue(failure.getMessage().contains("status"), failure.getMessage());
        assertTrue(failure.getMessage().contains("Integer"), failure.getMessage());
    }
}
