package com.github.appreciated.vortex_crud.core.workflow;

import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DynamicStateWorkflowTest {
    record Definition(String from, String to, String check, String action) {}

    private final List<Definition> rows = new ArrayList<>();
    private final List<String> calls = new ArrayList<>();

    @Test
    void rowsAddedAtRuntimeSelectRegisteredChecksAndActions() {
        var workflow = workflow();
        assertFalse(workflow.isTransitionAllowed("draft", "approved"));

        rows.add(new Definition("draft", "approved", "reviewer", "notify"));
        rows.add(new Definition("approved", "draft", null, DynamicStateWorkflow.NONE));

        assertTrue(workflow.isTransitionAllowed("draft", "approved"));
        assertTrue(workflow.apply("draft", "approved", "invoice", () -> calls.add("write")));
        assertEquals(List.of("reviewer", "write", "notify"), calls);
        calls.clear();
        assertTrue(workflow.apply("approved", "draft", "invoice", () -> calls.add("write")));
        assertEquals(List.of("write"), calls);
    }

    @Test
    void anUnregisteredCheckOrActionRejectsTheTransitionBeforeTheWrite() {
        rows.add(new Definition("draft", "approved", "typo", null));
        rows.add(new Definition("draft", "rejected", null, "typo"));

        for (String target : List.of("approved", "rejected")) {
            assertThrows(HookValidationException.class,
                    () -> workflow().apply("draft", target, "invoice", () -> fail("write")));
        }
    }

    @SuppressWarnings("unchecked")
    private StateWorkflow<String, String> workflow() {
        VortexCrudDataStore<String, Definition> store = mock(VortexCrudDataStore.class);
        when(store.getRecordsFromTableWhereFiltersEqual(anyList(), anyInt(), anyInt())).thenAnswer(call -> {
            List<com.github.appreciated.vortex_crud.core.config.model.RouteFilter<String>> filters = call.getArgument(0);
            return rows.stream().filter(row -> filters.stream().allMatch(filter ->
                    filter.value().equals("from".equals(filter.field()) ? row.from() : row.to()))).toList();
        });
        return DynamicStateWorkflow.<String, String, String, Definition>builder()
                .definitions(store)
                .fromField("from")
                .toField("to")
                .checkKey(Definition::check)
                .check("reviewer", transition -> calls.add("reviewer"))
                .actionKey(Definition::action)
                .action("notify", transition -> calls.add("notify"))
                .build();
    }
}
