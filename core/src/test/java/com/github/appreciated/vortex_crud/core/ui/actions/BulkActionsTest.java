package com.github.appreciated.vortex_crud.core.ui.actions;

import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.vaadin.flow.component.button.Button;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

class BulkActionsTest {

    @Test
    @SuppressWarnings("unchecked")
    void multiEntityActionRespectsSelectionBounds() {
        MultiEntityRouteAction<String, String> action = MultiEntityRouteAction.<String, String>builder()
                .componentFactory(() -> new Button("Bulk"))
                .minSelectionCount(2)
                .maxSelectionCount(3)
                .eachEntity((item, ctx) -> {})
                .build();

        VortexCrudDataStore<String, String> store = mock(VortexCrudDataStore.class);
        assertFalse(action.isEnabled(RouteActionContext.<String, String>builder().dataStore(store).selectedEntities(List.of("a")).build()));
        assertTrue(action.isEnabled(RouteActionContext.<String, String>builder().dataStore(store).selectedEntities(List.of("a", "b")).build()));
        assertTrue(action.isEnabled(RouteActionContext.<String, String>builder().dataStore(store).selectedEntities(List.of("a", "b", "c")).build()));
        assertFalse(action.isEnabled(RouteActionContext.<String, String>builder().dataStore(store).selectedEntities(List.of("a", "b", "c", "d")).build()));
    }

    @Test
    @SuppressWarnings("unchecked")
    void executeBatchProcessesAllItemsAndReportsPartialFailures() {
        VortexCrudDataStore<String, String> store = mock(VortexCrudDataStore.class);
        AtomicBoolean refreshed = new AtomicBoolean();
        List<String> processed = new ArrayList<>();

        RouteActionContext<String, String> ctx = RouteActionContext.<String, String>builder()
                .dataStore(store)
                .selectedEntities(List.of("ok1", "bad", "ok2"))
                .refreshCallback(() -> refreshed.set(true))
                .build();

        RouteActionContext.BatchResult result = ctx.executeBatch(item -> {
            if ("bad".equals(item)) {
                throw new HookValidationException("Cannot update bad");
            }
            processed.add(item);
        });

        assertEquals(2, result.succeeded());
        assertEquals(1, result.failed());
        assertEquals(List.of("ok1", "ok2"), processed);
        assertEquals(List.of("Cannot update bad"), result.errors());
        assertTrue(refreshed.get());
    }
}
