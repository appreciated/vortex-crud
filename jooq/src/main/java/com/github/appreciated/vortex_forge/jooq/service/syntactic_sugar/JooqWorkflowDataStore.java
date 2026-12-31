package com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar;

import com.github.appreciated.vortex_forge.core.entity.data_store.VortexTransactions;
import com.github.appreciated.vortex_forge.core.workflow.StateWorkflow;
import com.github.appreciated.vortex_forge.core.workflow.WorkflowDataStore;
import com.github.appreciated.vortex_forge.jooq.service.JooqDataStore;
import org.jooq.TableField;
import org.jooq.UpdatableRecord;

public final class JooqWorkflowDataStore {
    private JooqWorkflowDataStore() {
    }

    public static <R extends UpdatableRecord<R>, State> WorkflowDataStore<TableField<R, ?>, R, State> of(
            JooqDataStore<R> dataStore, TableField<R, State> stateField, StateWorkflow<State, R> workflow,
            VortexTransactions transactions) {
        return WorkflowDataStore.<TableField<R, ?>, R, State>builder()
                .dataStore(dataStore)
                .id(record -> record.key().get(0))
                .stateField(stateField)
                .state(record -> record.get(stateField))
                .workflow(workflow)
                .transactions(transactions)
                .build();
    }
}
