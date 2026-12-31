package com.github.appreciated.vortex_forge.core.ui;

import com.github.appreciated.vortex_forge.core.config.model.*;
import com.github.appreciated.vortex_forge.core.config.model.fields.TextField;
import com.github.appreciated.vortex_forge.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexTransactions;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.github.appreciated.vortex_forge.core.testsupport.MapReflectionService;
import com.github.appreciated.vortex_forge.core.testsupport.VaadinTestEnv;
import com.github.appreciated.vortex_forge.core.ui.factories.form.FormCreator;
import com.github.appreciated.vortex_forge.core.ui.factories.route.list.VortexListColumnCallback;
import com.github.appreciated.vortex_forge.core.ui.factories.route.list.VortexListColumnCallbackRegistry;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.data.binder.Binder;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class VortexEmbedTest {

    @Test
    @SuppressWarnings("unchecked")
    void embedFormCreatesRecordAndRunsFormLogicAndValidators() {
        try (VaadinTestEnv env = VaadinTestEnv.install()) {
            VortexDataStore<String, Map<String, Object>> store = mock();
            Map<String, Object> draft = new HashMap<>(Map.of("title", "Initial"));
            when(store.newInstance()).thenReturn(draft);
            when(store.insertRecord(draft)).thenReturn(99);
            Map<String, Object> saved = new HashMap<>(Map.of("id", 99, "title", "Updated"));
            when(store.getRecordById(99)).thenReturn(saved);

            VortexContext<Map<String, Object>, String, Object> context = mockFormContext(true);
            AtomicBoolean logicCalled = new AtomicBoolean(false);
            AtomicBoolean validatorCalled = new AtomicBoolean(false);

            FormRoute<Map<String, Object>, String, Object> route = FormRoute.<Map<String, Object>, String, Object>builder()
                    .helpText("form.help")
                    .fields(List.of(FormElement.<Map<String, Object>, String, Object>builder().field("title").label("field.title").build()))
                    .formLogic((binder, comps, entity, ctx) -> logicCalled.set(true))
                    .formValidators(List.of((entity, refl) -> validatorCalled.set(true)))
                    .build();
            route.dataStoreConfig(DataStoreConfig.<Map<String, Object>, String, Object>builder()
                    .dataStoreInstance(store)
                    .fields(Map.of("title", TextField.<Map<String, Object>, String, Object>builder().build()))
                    .build());

            AtomicReference<Map<String, Object>> callbackResult = new AtomicReference<>();
            Component embedded = VortexEmbed.form(route, null, context, callbackResult::set);

            assertTrue(logicCalled.get());
            Button saveBtn = findSaveButton(embedded);
            assertNotNull(saveBtn);
            saveBtn.click();

            assertTrue(validatorCalled.get());
            verify(store).insertRecord(draft);
            assertSame(saved, callbackResult.get());
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void embedFormUpdatesExistingRecordAndHandlesHookRejectionAndReadOnly() {
        try (VaadinTestEnv env = VaadinTestEnv.install()) {
            Map<String, Object> existing = new HashMap<>(Map.of("id", 5, "title", "Old"));
            VortexDataStore<String, Map<String, Object>> store = mock();
            when(store.getRecordById(5)).thenReturn(existing);
            when(store.getRecordById(999)).thenReturn(null);
            when(store.guardFormUpdate(eq(existing), any(), any())).thenAnswer(inv -> inv.getArgument(2));

            VortexContext<Map<String, Object>, String, Object> context = mockFormContext(true);
            FormRoute<Map<String, Object>, String, Object> route = FormRoute.<Map<String, Object>, String, Object>builder()
                    .fields(List.of(FormElement.<Map<String, Object>, String, Object>builder().field("title").label("field.title").build()))
                    .build();
            route.dataStoreConfig(DataStoreConfig.<Map<String, Object>, String, Object>builder()
                    .dataStoreInstance(store)
                    .fields(Map.of("title", TextField.<Map<String, Object>, String, Object>builder().build()))
                    .build());

            // Missing record throws
            assertThrows(IllegalArgumentException.class, () -> VortexEmbed.form(route, 999, context, null));

            // Update existing
            AtomicReference<Map<String, Object>> saved = new AtomicReference<>();
            Component embedded = VortexEmbed.form(route, 5, context, saved::set);
            findSaveButton(embedded).click();
            verify(store).updateRecord(existing);
            assertSame(existing, saved.get());

            // HookValidationException is caught and does not invoke onSaved
            doThrow(HookValidationException.forFieldKey("title", "err.bad")).when(store).updateRecord(existing);
            AtomicBoolean calledOnError = new AtomicBoolean(false);
            Component errorEmbedded = VortexEmbed.form(route, 5, context, r -> calledOnError.set(true));
            findSaveButton(errorEmbedded).click();
            assertFalse(calledOnError.get());

            // Read-only omits Save button
            VortexContext<Map<String, Object>, String, Object> readOnlyCtx = mockFormContext(false);
            Component readOnlyEmbedded = VortexEmbed.form(route, 5, readOnlyCtx, null);
            assertNull(findSaveButton(readOnlyEmbedded));
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void embedGridConfiguresColumnsAndDataProvider() {
        try (VaadinTestEnv env = VaadinTestEnv.install()) {
            VortexDataStore<String, Map<String, Object>> store = mock();
            DataStoreConfig<Map<String, Object>, String, Object> dsConfig = DataStoreConfig.<Map<String, Object>, String, Object>builder()
                    .dataStoreInstance(store)
                    .fields(Map.of("title", TextField.<Map<String, Object>, String, Object>builder().build()))
                    .build();

            ListRoute<Map<String, Object>, String, Object> listRoute = ListRoute.<Map<String, Object>, String, Object>builder()
                    .dataStoreConfig(dsConfig)
                    .title("list.title")
                    .searchField("title")
                    .columns(List.of(FormElement.<Map<String, Object>, String, Object>builder().field("title").label("col.title").build()))
                    .build();

            VortexListColumnCallback<Map<String, Object>, String, Object> callback = (grid, col, factory, field) ->
                    grid.addColumn(item -> ((Map<?, ?>) item).get(col.field())).setHeader(col.label());
            VortexListColumnCallbackRegistry<Map<String, Object>, String, Object> registry = mock();
            when(registry.getCallback(listRoute)).thenReturn(callback);

            VortexContext<Map<String, Object>, String, Object> context = mock();
            when(context.columnCallbackRegistry()).thenReturn(registry);

            Grid<Object> grid = VortexEmbed.grid(listRoute, context, item -> {});
            assertEquals(1, grid.getColumns().size());
            assertEquals("empty.no-items", grid.getEmptyStateText());
        }
    }

    @SuppressWarnings("unchecked")
    private VortexContext<Map<String, Object>, String, Object> mockFormContext(boolean canWrite) {
        VortexContext<Map<String, Object>, String, Object> context = mock(VortexContext.class);
        when(context.canWrite(any(), any())).thenReturn(canWrite);
        when(context.reflectionService()).thenReturn(new MapReflectionService());
        when(context.transactions()).thenReturn(mock(VortexTransactions.class));
        FormCreator<Map<String, Object>, String, Object> creator = mock();
        when(creator.bindAndAddToLayout(any(), any(), any(), any(), any(), any(), any(Binder.class), any(FormLayout.class)))
                .thenAnswer(inv -> {
                    var tf = new com.vaadin.flow.component.textfield.TextField("title");
                    ((FormLayout) inv.getArgument(7)).add(tf);
                    return Map.of("title", tf);
                });
        when(context.formCreator()).thenReturn(creator);
        return context;
    }

    private Button findSaveButton(Component root) {
        return root.getChildren()
                .filter(HorizontalLayout.class::isInstance)
                .flatMap(Component::getChildren)
                .filter(Button.class::isInstance)
                .map(Button.class::cast)
                .findFirst()
                .orElse(null);
    }
}
