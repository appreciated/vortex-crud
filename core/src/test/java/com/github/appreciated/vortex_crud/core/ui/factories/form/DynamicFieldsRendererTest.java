package com.github.appreciated.vortex_crud.core.ui.factories.form;

import com.github.appreciated.vortex_crud.core.config.model.DataStoreConfig;
import com.github.appreciated.vortex_crud.core.config.model.DynamicFieldsConfiguration;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.core.testsupport.MapReflectionService;
import com.vaadin.flow.component.HasLabel;
import com.vaadin.flow.component.HasValue;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.data.binder.Binder;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DynamicFieldsRendererTest {
    private final Binder<Object> binder = new Binder<>();
    private final FormLayout form = new FormLayout();

    @Test
    void activeFieldsAreShownInOrderAndSavedTogether() throws Exception {
        Map<String, Object> task = new HashMap<>(Map.of("custom", "{\"severity\":\"Low\",\"legacy\":\"kept\"}"));
        render(task, definition("due", "date", 3, true), definition("severity", "select", 1, true), definition("hidden", "text", 0, false),
                definition("parts", "multiselect", 2, true), definition("effort", "number", 4, true), definition("billable", "checkbox", 5, true));

        assertEquals(List.of("severity", "parts", "due", "effort", "billable"),
                form.getChildren().map(component -> ((HasLabel) component).getLabel()).toList());
        assertEquals("Low", input(0).getValue());

        input(0).setValue("High");
        input(1).setValue(Set.of("High"));
        input(2).setValue(LocalDate.of(2026, 3, 1));
        input(3).setValue(2.5);
        input(4).setValue(true);
        binder.writeBean(task);

        assertEquals(Map.of("severity", "High", "legacy", "kept", "parts", List.of("High"), "due", "2026-03-01", "effort", 2.5, "billable", true),
                new ObjectMapper().readValue((String) task.get("custom"), Map.class));
    }

    @Test
    void requiredFieldsBlockSaving() {
        Map<String, Object> client = definition("client", "text", 1, true);
        client.put("required", 1);
        render(new HashMap<>(), client);

        assertFalse(binder.validate().isOk());
        input(0).setValue("Ridgeline");
        assertTrue(binder.validate().isOk());
    }

    @Test
    void unreadableValuesAreNotReplacedByAnEmptyForm() {
        assertThrows(IllegalStateException.class,
                () -> render(new HashMap<>(Map.of("custom", "{broken")), definition("client", "text", 1, true)));
    }

    private Map<String, Object> definition(String name, String type, int order, boolean active) {
        return new HashMap<>(Map.of("name", name, "label", name, "type", type, "order", order, "active", active, "options", "[\"Low\",\"High\"]"));
    }

    @SafeVarargs
    private void render(Map<String, Object> entity, Map<String, Object>... definitions) {
        VortexCrudDataStore<String, Object> store = mock();
        when(store.getRecordsFromTableWhereColumnEquals(eq("entity"), eq("task"), anyInt(), anyInt())).thenReturn(List.of(definitions));
        VortexCrudContext<Object, String, Object> context = mock();
        when(context.reflectionService()).thenReturn(new MapReflectionService());
        var configuration = DynamicFieldsConfiguration.<Object, String, Object>builder()
                .definitionsDataStoreConfig(DataStoreConfig.<Object, String, Object>builder().dataStoreInstance(store).fields(Map.of()).build())
                .entityType("task").entityTypeField("entity").fieldNameField("name").fieldLabelField("label").fieldTypeField("type")
                .optionsField("options").requiredField("required").orderField("order").activeField("active").storageField("custom").build();
        new DynamicFieldsRenderer<Object, String, Object>(false).bindAndAddToLayout(configuration, "task", entity, context, binder, form);
        binder.readBean(entity);
    }

    @SuppressWarnings("unchecked")
    private HasValue<?, Object> input(int index) {
        return (HasValue<?, Object>) form.getChildren().toList().get(index);
    }
}
