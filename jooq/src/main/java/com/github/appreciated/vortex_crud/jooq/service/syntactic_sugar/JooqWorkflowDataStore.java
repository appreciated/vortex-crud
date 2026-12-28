package com.github.appreciated.vortex_crud.jooq.service.syntactic_sugar;

import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudTransactions;
import com.github.appreciated.vortex_crud.core.workflow.StateWorkflow;
import com.github.appreciated.vortex_crud.core.workflow.WorkflowDataStore;
import com.github.appreciated.vortex_crud.jooq.service.JooqDataStore;
import org.jooq.TableField;
import org.jooq.UpdatableRecord;

public final class JooqWorkflowDataStore {
    private JooqWorkflowDataStore() {
    }

    public static <R extends UpdatableRecord<R>, State> WorkflowDataStore<TableField<R, ?>, R, State> of(
            JooqDataStore<R> dataStore, TableField<R, State> stateField, StateWorkflow<State, R> workflow,
            VortexCrudTransactions transactions) {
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
