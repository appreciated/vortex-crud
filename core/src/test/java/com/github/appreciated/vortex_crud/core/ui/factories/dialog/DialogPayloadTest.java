package com.github.appreciated.vortex_crud.core.ui.factories.dialog;

import com.github.appreciated.vortex_crud.core.config.model.ContainsRouteFilter;
import com.github.appreciated.vortex_crud.core.config.model.DynamicRouteFilter;
import com.github.appreciated.vortex_crud.core.config.model.PeriodRouteFilter;
import com.github.appreciated.vortex_crud.core.config.model.RouteFilter;
import com.github.appreciated.vortex_crud.core.config.model.StaticRouteFilter;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DialogPayloadTest {

    /**
     * Example of an application-defined custom payload type implementing {@link EntityDialogPayload}.
     */
    record StoryMapCellPayload(Integer projectId, Integer milestoneId, Integer sprintId)
            implements EntityDialogPayload<Map<String, Object>, String> {
        @Override
        public void applyBeforeBind(Map<String, Object> entity,
                                    VortexCrudDataStore<String, Map<String, Object>> dataStore,
                                    VortexCrudContext<Map<String, Object>, String, ?> context) {
            entity.put("projectId", projectId);
            entity.put("milestoneId", milestoneId);
            entity.put("sprintId", sprintId);
        }

        @Override
        public void applyBeforeSave(Map<String, Object> entity,
                                    VortexCrudDataStore<String, Map<String, Object>> dataStore,
                                    VortexCrudContext<Map<String, Object>, String, ?> context) {
            entity.putIfAbsent("projectId", projectId);
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void newRecordsStartWithTheFiltersOfTheirListButCanLeaveThem() {
        List<RouteFilter<String>> filters = List.of(new StaticRouteFilter<>("status", "open"), new DynamicRouteFilter<>("assignee", () -> 2),
                new ContainsRouteFilter<>("title", "a"), new PeriodRouteFilter<>("start", null, LocalDateTime.MIN, LocalDateTime.MAX));
        Map<String, Object> entity = new HashMap<>();
        ReflectionService<String> reflection = mock(ReflectionService.class);
        doAnswer(call -> entity.put(call.getArgument(1), call.getArgument(2))).when(reflection).setValue(any(), any(), any());
        VortexCrudContext<Object, String, Object> context = mock(VortexCrudContext.class);
        when(context.reflectionService()).thenReturn(reflection);
        var payload = FormDialogPayload.<String>builder().matching(filters).build();

        payload.applyBeforeBind(entity, mock(VortexCrudDataStore.class), context);
        assertEquals(Map.of("status", "open", "assignee", 2), entity);

        entity.put("assignee", null);
        payload.applyBeforeSave(entity, mock(VortexCrudDataStore.class), context);
        assertNull(entity.get("assignee"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void formDialogPayloadAppliesMultipleFieldsBeforeBindAndOnlyMissingFieldsBeforeSave() {
        Map<String, Object> entity = new HashMap<>();

        ReflectionService<String> reflection = mock(ReflectionService.class);
        when(reflection.getValue(any(), any())).thenAnswer(inv -> entity.get(inv.getArgument(1)));
        doAnswer(inv -> {
            entity.put(inv.getArgument(1), inv.getArgument(2));
            return null;
        }).when(reflection).setValue(any(), any(), any());

        VortexCrudContext<Object, String, Object> context = mock(VortexCrudContext.class);
        when(context.reflectionService()).thenReturn(reflection);
        when(context.foreignKeyResolutionStrategy()).thenReturn(null);
        when(context.fieldNameResolver()).thenReturn(null);

        VortexCrudDataStore<String, Object> store = mock(VortexCrudDataStore.class);

        FormDialogPayload<String> payload = FormDialogPayload.<String>builder()
                .field("milestone_id", 10)
                .field("sprint_id", 20)
                .field("project_id", 1)
                .build();

        assertNull(payload.entityId());
        assertEquals(3, payload.initialFieldValues().size());

        payload.applyBeforeBind(entity, store, context);
        assertEquals(10, entity.get("milestone_id"));
        assertEquals(20, entity.get("sprint_id"));
        assertEquals(1, entity.get("project_id"));

        // Simulate user changing sprint_id in the form, while project_id was hidden and cleared by binder
        entity.put("sprint_id", 99);
        entity.remove("project_id");

        payload.applyBeforeSave(entity, store, context);
        assertEquals(10, entity.get("milestone_id"));
        assertEquals(99, entity.get("sprint_id")); // user edit preserved
        assertEquals(1, entity.get("project_id"));  // hidden FK restored
    }

    @Test
    @SuppressWarnings("unchecked")
    void customEntityDialogPayloadWorksWithoutSubclassingDialogFactory() {
        Map<String, Object> entity = new HashMap<>();
        StoryMapCellPayload customPayload = new StoryMapCellPayload(7, 11, 22);

        VortexCrudDataStore<String, Map<String, Object>> store = mock(VortexCrudDataStore.class);
        VortexCrudContext<Map<String, Object>, String, Object> context = mock(VortexCrudContext.class);

        customPayload.applyBeforeBind(entity, store, context);
        assertEquals(7, entity.get("projectId"));
        assertEquals(11, entity.get("milestoneId"));
        assertEquals(22, entity.get("sprintId"));

        entity.remove("projectId");
        customPayload.applyBeforeSave(entity, store, context);
        assertEquals(7, entity.get("projectId"));
    }

    @Test
    void connectDialogPayloadCarriesAssociationIdentifiers() {
        ConnectDialogPayload<String> payload = new ConnectDialogPayload<>(42, 42, "task_id");
        assertEquals(42, payload.entityId());
        assertEquals(42, payload.foreignKeyValue());
        assertEquals("task_id", payload.foreignKeyField());
    }
}
