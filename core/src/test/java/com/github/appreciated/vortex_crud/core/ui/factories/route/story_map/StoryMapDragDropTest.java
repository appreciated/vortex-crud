package com.github.appreciated.vortex_crud.core.ui.factories.route.story_map;

import com.github.appreciated.vortex_crud.core.config.RouteIdContext;
import com.github.appreciated.vortex_crud.core.config.VortexCrudPathToRouteResolver;
import com.github.appreciated.vortex_crud.core.config.model.DataStoreConfig;
import com.github.appreciated.vortex_crud.core.config.model.StoryMapRoute;
import com.github.appreciated.vortex_crud.core.entity.VortexCrudDataStoreUtilStrategy;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.core.ui.factories.route.story_map.component.StoryMapView;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

class StoryMapDragDropTest {

    @Test
    @SuppressWarnings("unchecked")
    void moveCardUpdatesBothMilestoneAndSprintWithTypedIdsAndPersists() {
        Map<String, Object> task = new HashMap<>(Map.of("id", 100, "title", "Build API", "milestone_id", 1, "sprint_id", 1));
        Map<String, Object> milestone1 = Map.of("id", 1, "title", "v1.0");
        Map<String, Object> milestone2 = Map.of("id", 2, "title", "v2.0");
        Map<String, Object> sprint1 = Map.of("id", 1, "name", "Sprint 1");
        Map<String, Object> sprint2 = Map.of("id", 2, "name", "Sprint 2");

        VortexCrudDataStore<String, Object> cardStore = mock(VortexCrudDataStore.class);
        when(cardStore.getRecordsFromTableWhereFiltersEqual(any(), anyInt(), anyInt())).thenReturn(List.of(task));

        VortexCrudDataStore<String, Object> backboneStore = mock(VortexCrudDataStore.class);
        when(backboneStore.getRecordsFromTableWhereFiltersEqual(any(), anyInt(), anyInt())).thenReturn(List.of(milestone1, milestone2));

        VortexCrudDataStore<String, Object> sliceStore = mock(VortexCrudDataStore.class);
        when(sliceStore.getRecordsFromTableWhereFiltersEqual(any(), anyInt(), anyInt())).thenReturn(List.of(sprint1, sprint2));

        DataStoreConfig<Object, String, Object> cardConfig = mock(DataStoreConfig.class);
        when(cardConfig.dataStoreInstance()).thenReturn(cardStore);
        DataStoreConfig<Object, String, Object> backboneConfig = mock(DataStoreConfig.class);
        when(backboneConfig.dataStoreInstance()).thenReturn(backboneStore);
        DataStoreConfig<Object, String, Object> sliceConfig = mock(DataStoreConfig.class);
        when(sliceConfig.dataStoreInstance()).thenReturn(sliceStore);

        ReflectionService<String> reflection = mock(ReflectionService.class);
        when(reflection.getId(any())).thenAnswer(inv -> ((Map<String, Object>) inv.getArgument(0)).get("id"));
        when(reflection.getValue(any(), any())).thenAnswer(inv -> ((Map<String, Object>) inv.getArgument(0)).get(inv.getArgument(1)));
        when(reflection.getString(any(), any())).thenAnswer(inv -> {
            Object val = ((Map<String, Object>) inv.getArgument(0)).get(inv.getArgument(1));
            return val != null ? val.toString() : null;
        });
        doAnswer(inv -> {
            ((Map<String, Object>) inv.getArgument(0)).put(inv.getArgument(1), inv.getArgument(2));
            return null;
        }).when(reflection).setValue(any(), any(), any());

        VortexCrudDataStoreUtilStrategy util = mock(VortexCrudDataStoreUtilStrategy.class);
        when(util.getId(any())).thenAnswer(inv -> String.valueOf(((Map<String, Object>) inv.getArgument(0)).get("id")));

        VortexCrudContext<Object, String, Object> context = mock(VortexCrudContext.class);
        when(context.reflectionService()).thenReturn(reflection);
        when(context.dataStoreUtil()).thenReturn(util);

        VortexCrudPathToRouteResolver resolver = mock(VortexCrudPathToRouteResolver.class);
        when(resolver.determineActiveRouteIndex()).thenReturn(0);
        when(resolver.getRouteIdContext(0)).thenReturn(new RouteIdContext());

        StoryMapRoute<Object, String, Object> route = StoryMapRoute.<Object, String, Object>builder()
                .dataStoreConfig(cardConfig)
                .title("Story Map")
                .titleField("title")
                .backboneDataStoreConfig(backboneConfig)
                .backboneTitleField("title")
                .columnField("milestone_id")
                .sliceDataStoreConfig(sliceConfig)
                .sliceTitleField("name")
                .rowField("sprint_id")
                .build();

        StoryMapView<Object, String, Object> view = new StoryMapView<>(route, context, resolver);

        // Drag card from (Milestone 1, Sprint 1) -> (Milestone 2, Sprint 2)
        view.moveCard(task, 2, 2);
        assertEquals(2, task.get("milestone_id"));
        assertEquals(2, task.get("sprint_id"));
        verify(cardStore, times(1)).updateRecord(task);

        // Drag card to Backlog (null sprint)
        view.moveCard(task, 2, null);
        assertEquals(2, task.get("milestone_id"));
        assertNull(task.get("sprint_id"));
        verify(cardStore, times(2)).updateRecord(task);
    }
}
