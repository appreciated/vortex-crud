package com.github.appreciated.vortex_crud.core.workflow;

import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudTransactions;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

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
}
