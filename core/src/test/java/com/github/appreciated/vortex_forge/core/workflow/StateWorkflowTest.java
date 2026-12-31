package com.github.appreciated.vortex_forge.core.workflow;

import com.github.appreciated.vortex_forge.core.entity.data_store.HookValidationException;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class StateWorkflowTest {
    @Test
    void checksBeforeWriteAndRunsOnlyTheSelectedActionAfterAWinningWrite() {
        var calls = new ArrayList<String>();
        var workflow = StateWorkflow.<String, String>builder()
                .transition("draft", "approved", rule -> rule
                        .check(transition -> {
                            calls.add("check");
                            if (transition.context().isBlank()) throw HookValidationException.of("Approval requires a reviewer.");
                        })
                        .action(transition -> calls.add("approved")))
                .transition("draft", "discarded", rule -> rule.action(transition -> calls.add("discarded")))
                .build();

        assertThrows(HookValidationException.class, () -> workflow.apply("approved", "draft", "reviewer", () -> fail("write")));
        assertThrows(HookValidationException.class, () -> workflow.apply("draft", "approved", "", () -> fail("write")));
        assertEquals(List.of("check"), calls);
        calls.clear();
        assertFalse(workflow.apply("draft", "approved", "reviewer", () -> false));
        assertEquals(List.of("check"), calls);
        calls.clear();
        assertTrue(workflow.apply("draft", "approved", "reviewer", () -> calls.add("write")));
        assertEquals(List.of("check", "write", "approved"), calls);
    }
}
