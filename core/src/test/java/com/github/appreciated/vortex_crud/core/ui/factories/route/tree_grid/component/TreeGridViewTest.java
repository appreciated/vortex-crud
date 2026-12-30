package com.github.appreciated.vortex_crud.core.ui.factories.route.tree_grid.component;

import com.github.appreciated.vortex_crud.core.config.RouteIdContext;
import com.github.appreciated.vortex_crud.core.config.VortexCrudPathToRouteResolver;
import com.github.appreciated.vortex_crud.core.config.model.*;
import com.github.appreciated.vortex_crud.core.config.model.fields.SelectField;
import com.github.appreciated.vortex_crud.core.config.model.fields.TextField;
import com.github.appreciated.vortex_crud.core.entity.VortexCrudDataStoreUtilStrategy;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.service.VortexCrudConfigService;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.core.testsupport.MapReflectionService;
import com.github.appreciated.vortex_crud.core.testsupport.VaadinTestEnv;
import com.github.appreciated.vortex_crud.core.ui.components.RouteHeaderBarWithSaveDeleteBack;
import com.github.appreciated.vortex_crud.core.ui.components.SearchField;
import com.github.appreciated.vortex_crud.core.ui.factories.dialog.FormDialogPayload;
import com.github.appreciated.vortex_crud.core.ui.factories.dialog.VortexCrudDialogFactory;
import com.github.appreciated.vortex_crud.core.ui.factories.form.elements.fields.functions.ReferenceFieldValueStrategy;
import com.github.appreciated.vortex_crud.core.ui.icons.VortexCrudIconSet;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ComponentUtil;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.treegrid.TreeGrid;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class TreeGridViewTest {

    @Test
    @SuppressWarnings("unchecked")
    void buildsColumnsFiltersBySearchAndReparentsViaDragAndDrop() {
        try (VaadinTestEnv env = VaadinTestEnv.install()) {
            Map<String, Object> root = new HashMap<>(Map.of("id", "1", "title", "Epic", "status", "OPEN", "notes", "Top"));
            Map<String, Object> child = new HashMap<>(Map.of("id", "2", "parentId", "1", "title", "Story", "status", "OPEN", "notes", "Mid"));
            Map<String, Object> grandChild = new HashMap<>(Map.of("id", "3", "parentId", "2", "title", "Task", "status", "OPEN", "notes", "Leaf"));
            Map<String, Object> other = new HashMap<>(Map.of("id", "4", "title", "Other", "status", "OPEN", "notes", "Side"));
            List<Map<String, Object>> records = new ArrayList<>(List.of(root, child, grandChild, other));

            VortexCrudDataStore<String, Map<String, Object>> store = mock(VortexCrudDataStore.class);
            when(store.getRecordsFromTable(0, 1000)).thenAnswer(inv -> new ArrayList<>(records));

            VortexCrudDialogFactory<Map<String, Object>, String, Object> dialogFactory = mock(VortexCrudDialogFactory.class);
            Dialog mockDialog = new Dialog();
            when(dialogFactory.create(any(), any(), isNull(), any(), any(), any(), any())).thenReturn(mockDialog);

            FormRoute<Map<String, Object>, String, Object> form = FormRoute.<Map<String, Object>, String, Object>builder()
                    .fields(List.of(FormElement.<Map<String, Object>, String, Object>builder().field("title").label("col.title").build()))
                    .build();

            TreeGridRoute<Map<String, Object>, String, Object> route = buildRoute(store, form, dialogFactory, List.of(), null, null);
            VortexCrudContext<Map<String, Object>, String, Object> context = mockContext(true);
            VortexCrudPathToRouteResolver resolver = mockResolver(null);

            TreeGridView<Map<String, Object>, String, Object> view = new TreeGridView<>(route, context, resolver);
            env.ui().add(view);

            TreeGrid<Object> grid = findTreeGrid(view);
            assertEquals(3, grid.getColumns().size());
            assertTrue(grid.isRowsDraggable());
            assertEquals(List.of(root, other), grid.getTreeData().getRootItems());
            assertEquals(List.of(child), grid.getTreeData().getChildren(root));

            // Reparenting null or self -> ignored
            view.reparent(null, root);
            view.reparent(root, null);
            view.reparent(root, root);
            verify(store, never()).updateRecordById(any());

            // Reparenting parent onto its own descendant -> cycle prevented, ignored
            view.reparent(root, grandChild);
            verify(store, never()).updateRecordById(any());

            // Valid reparent: move 'other' under 'root'
            view.reparent(other, root);
            assertEquals("1", other.get("parentId"));
            verify(store).updateRecordById(other);
            assertEquals(List.of(child, other), grid.getTreeData().getChildren(root));

            // SearchField filters items in-memory
            SearchField searchField = view.getChildren().filter(SearchField.class::isInstance).map(SearchField.class::cast).findFirst().orElseThrow();
            searchField.setValue("story");
            assertEquals(List.of(child), grid.getTreeData().getRootItems());

            // Header create button opens quick create dialog
            Button createBtn = findHeaderButtons(view).getFirst();
            createBtn.click();
            assertTrue(mockDialog.isOpened());
            verify(dialogFactory).create(any(FormDialogPayload.class), eq(form), isNull(), any(), eq(context), any(), any());
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void appliesParentRouteFilterAndRespectsReadOnly() {
        try (VaadinTestEnv env = VaadinTestEnv.install()) {
            Map<String, Object> item = new HashMap<>(Map.of("id", "10", "title", "Scoped", "projectId", "proj-1"));
            VortexCrudDataStore<String, Map<String, Object>> store = mock(VortexCrudDataStore.class);
            when(store.getRecordsFromTableWhereFiltersEqual(anyList(), eq(0), eq(1000))).thenReturn(List.of(item));

            FormRoute<Map<String, Object>, String, Object> form = FormRoute.<Map<String, Object>, String, Object>builder()
                    .fields(List.of(FormElement.<Map<String, Object>, String, Object>builder().field("title").label("col.title").build()))
                    .build();

            List<RouteFilter<String>> baseFilters = List.of(new StaticRouteFilter<>("archived", false));
            TreeGridRoute<Map<String, Object>, String, Object> route = buildRoute(store, form, null, baseFilters, "projects", "projectId");
            VortexCrudContext<Map<String, Object>, String, Object> readOnlyCtx = mockContext(false);
            VortexCrudPathToRouteResolver resolver = mockResolver("proj-1");

            TreeGridView<Map<String, Object>, String, Object> view = new TreeGridView<>(route, readOnlyCtx, resolver);
            TreeGrid<Object> grid = findTreeGrid(view);

            assertFalse(grid.isRowsDraggable());
            assertEquals(List.of(item), grid.getTreeData().getRootItems());

            ArgumentCaptor<List<RouteFilter<String>>> filtersCaptor = ArgumentCaptor.forClass(List.class);
            verify(store).getRecordsFromTableWhereFiltersEqual(filtersCaptor.capture(), eq(0), eq(1000));
            assertEquals(2, filtersCaptor.getValue().size());
        }
    }

    private TreeGridRoute<Map<String, Object>, String, Object> buildRoute(
            VortexCrudDataStore<String, Map<String, Object>> store,
            FormRoute<Map<String, Object>, String, Object> form,
            VortexCrudDialogFactory<Map<String, Object>, String, Object> dialogFactory,
            List<RouteFilter<String>> filters,
            String parentRouteName,
            String parentRouteField) {
        Map<String, Field<Map<String, Object>, String, Object>> fields = new LinkedHashMap<>();
        fields.put("title", TextField.<Map<String, Object>, String, Object>builder().build());
        fields.put("status", SelectField.<Map<String, Object>, String, Object>builder().values("status").build());
        fields.put("notes", TextField.<Map<String, Object>, String, Object>builder().build());

        DataStoreConfig<Map<String, Object>, String, Object> dsConfig = DataStoreConfig.<Map<String, Object>, String, Object>builder()
                .dataStoreInstance(store)
                .fields(fields)
                .build();

        return TreeGridRoute.<Map<String, Object>, String, Object>builder()
                .dataStoreConfig(dsConfig)
                .title("tree.title")
                .parentField("parentId")
                .searchField("title")
                .filters(filters)
                .parentRouteName(parentRouteName)
                .parentRouteField(parentRouteField)
                .form(form)
                .dialogFactory(dialogFactory)
                .columns(List.of(
                        FormElement.<Map<String, Object>, String, Object>builder().field("title").label("col.title").build(),
                        FormElement.<Map<String, Object>, String, Object>builder().field("status").label("col.status").build(),
                        FormElement.<Map<String, Object>, String, Object>builder().field("notes").label("col.notes").build()
                ))
                .build();
    }

    @SuppressWarnings("unchecked")
    private VortexCrudContext<Map<String, Object>, String, Object> mockContext(boolean canWrite) {
        VortexCrudContext<Map<String, Object>, String, Object> context = mock(VortexCrudContext.class);
        when(context.reflectionService()).thenReturn(new MapReflectionService());
        VortexCrudDataStoreUtilStrategy util = mock(VortexCrudDataStoreUtilStrategy.class);
        when(util.getId(any())).thenAnswer(inv -> String.valueOf(((Map<?, ?>) inv.getArgument(0)).get("id")));
        when(context.dataStoreUtil()).thenReturn(util);
        when(context.referenceFieldValueStrategy()).thenReturn(mock(ReferenceFieldValueStrategy.class));
        when(context.iconSet()).thenReturn(VortexCrudIconSet.vaadinDefaults());
        when(context.canWrite(any())).thenReturn(canWrite);

        LinkedHashMap<Object, String> statuses = new LinkedHashMap<>();
        statuses.put("OPEN", "status.open");
        Selects selects = Selects.builder().configs(Map.of("status", statuses)).build();
        Application<Map<String, Object>, String, Object> app = mock(Application.class);
        when(app.selects()).thenReturn(selects);
        VortexCrudConfigService<Map<String, Object>, String, Object> cfg = mock(VortexCrudConfigService.class);
        when(cfg.configuration()).thenReturn(app);
        when(context.configService()).thenReturn(cfg);
        return context;
    }

    private VortexCrudPathToRouteResolver mockResolver(Object parentRouteId) {
        VortexCrudPathToRouteResolver resolver = mock(VortexCrudPathToRouteResolver.class);
        when(resolver.determineViewIndex()).thenReturn(0);
        when(resolver.buildPathUpToIndex(anyInt(), anyString())).thenReturn("tree/create");
        if (parentRouteId != null) {
            RouteIdContext idCtx = mock(RouteIdContext.class);
            when(idCtx.getIdForRoute("projects")).thenReturn(parentRouteId);
            when(resolver.getRouteIdContext(0)).thenReturn(idCtx);
        }
        return resolver;
    }

    @SuppressWarnings("unchecked")
    private TreeGrid<Object> findTreeGrid(TreeGridView<?, ?, ?> view) {
        return view.getChildren()
                .filter(TreeGrid.class::isInstance)
                .map(c -> (TreeGrid<Object>) c)
                .findFirst().orElseThrow();
    }

    private List<Button> findHeaderButtons(Component root) {
        return root.getChildren()
                .filter(RouteHeaderBarWithSaveDeleteBack.class::isInstance)
                .flatMap(this::collectButtons)
                .toList();
    }

    private java.util.stream.Stream<Button> collectButtons(Component c) {
        if (c instanceof Button b) {
            return java.util.stream.Stream.of(b);
        }
        return c.getChildren().flatMap(this::collectButtons);
    }
}
