package com.github.appreciated.vortex_forge.core.ui.factories.form;

import com.github.appreciated.vortex_forge.core.config.model.GridRoute;
import com.github.appreciated.vortex_forge.core.config.model.KanbanRoute;
import com.github.appreciated.vortex_forge.core.config.model.fields.CheckboxField;
import com.github.appreciated.vortex_forge.core.config.model.fields.DateTimePickerField;
import com.github.appreciated.vortex_forge.core.config.model.fields.TextField;
import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_forge.core.ui.factories.route.VortexRouteFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.route.kanban.KanbanFactory;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.datetimepicker.DateTimePicker;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.data.binder.Binder;
import com.vaadin.flow.data.binder.ValidationResult;
import com.vaadin.flow.data.binder.Validator;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DataBinderTest {

    private final DataBinder<Object, String, Object> dataBinder = new DataBinder<>();

    @Test
    void nonHasValueComponentFailsWithDescriptiveError() {
        ReflectionService<String> reflection = Mockito.mock();
        var field = TextField.<Object, String, Object>builder().build();

        IllegalStateException failure = assertThrows(IllegalStateException.class, () ->
                dataBinder.bindComponent(new Div(), "title", field, new Object(), new Binder<>(Object.class), reflection));
        assertTrue(failure.getMessage().contains("title"), failure.getMessage());
        assertTrue(failure.getMessage().contains("Div"), failure.getMessage());
        assertTrue(failure.getMessage().contains("HasValue"), failure.getMessage());
    }

    @Test
    void unexpectedRuntimeValueTypeForCheckboxFailsWithDescriptiveError() {
        ReflectionService<String> reflection = Mockito.mock();
        Object entity = new Object();
        Mockito.when(reflection.getValue(entity, "enabled")).thenReturn("yes");
        var field = CheckboxField.<Object, String, Object>builder().build();
        var binder = new Binder<>(Object.class);

        dataBinder.bindComponent(new Checkbox(), "enabled", field, entity, binder, reflection, Integer.class);

        IllegalStateException failure = assertThrows(IllegalStateException.class, () -> binder.readBean(entity));
        assertTrue(failure.getMessage().contains("enabled"), failure.getMessage());
        assertTrue(failure.getMessage().contains("Integer"), failure.getMessage());
        assertTrue(failure.getMessage().contains("String"), failure.getMessage());
    }

    @Test
    void validatorExpectingWrongValueTypeFailsWithDescriptiveError() {
        ReflectionService<String> reflection = Mockito.mock();
        Object entity = new Object();
        Mockito.when(reflection.getValue(entity, "title")).thenReturn("hello");
        Validator<Integer> integerValidator = (value, ctx) -> value > 0 ? ValidationResult.ok() : ValidationResult.error("bad");
        var field = TextField.<Object, String, Object>builder()
                .validators(List.of(integerValidator))
                .build();
        var binder = new Binder<>(Object.class);
        var input = new com.vaadin.flow.component.textfield.TextField();

        dataBinder.bindComponent(input, "title", field, entity, binder, reflection, String.class);
        binder.readBean(entity);

        IllegalStateException failure = assertThrows(IllegalStateException.class, () -> input.setValue("updated"));
        assertTrue(failure.getMessage().contains("title"), failure.getMessage());
        assertTrue(failure.getMessage().contains("TextField"), failure.getMessage());
        assertTrue(failure.getMessage().contains("String"), failure.getMessage());
    }

    @Test
    void savingKeepsValuesThatTheInputOnlyShowsDifferently() throws Exception {
        var createdAt = LocalDateTime.of(2026, 12, 29, 23, 29, 38, 639_748_000);
        Map<String, Object> stored = new HashMap<>();
        stored.put("phone", null);
        stored.put("created", createdAt);
        ReflectionService<String> reflection = reflectionOf(stored);
        Mockito.when(reflection.getId(stored)).thenReturn(1);
        var phone = new com.vaadin.flow.component.textfield.TextField();
        var created = new DateTimePicker();
        var binder = new Binder<>(Object.class);
        dataBinder.bindComponent(phone, "phone", TextField.<Object, String, Object>builder().build(), stored, binder, reflection);
        dataBinder.bindComponent(created, "created", DateTimePickerField.<Object, String, Object>builder().build(), stored, binder, reflection);
        binder.setBean(stored);

        // The browser only knows milliseconds
        created.setValue(createdAt.truncatedTo(ChronoUnit.MILLIS));
        binder.writeBean(stored);
        assertNull(stored.get("phone"));
        assertEquals(createdAt, stored.get("created"));

        phone.setValue("123");
        created.setValue(createdAt.plusMinutes(1));
        binder.writeBean(stored);
        assertEquals("123", stored.get("phone"));
        assertEquals(createdAt.plusMinutes(1).truncatedTo(ChronoUnit.MILLIS), stored.get("created"));

        phone.clear();
        binder.writeBean(stored);
        assertNull(stored.get("phone"), "as before the user typed something");
    }

    @Test
    void savingStoresWhatTheUserEmptied() throws Exception {
        Map<String, Object> stored = new HashMap<>(Map.of("phone", "123"));
        ReflectionService<String> reflection = reflectionOf(stored);
        Mockito.when(reflection.getId(stored)).thenReturn(1);
        var phone = new com.vaadin.flow.component.textfield.TextField();
        var binder = new Binder<>(Object.class);
        dataBinder.bindComponent(phone, "phone", TextField.<Object, String, Object>builder().build(), stored, binder, reflection);
        binder.setBean(stored);
        phone.clear();
        binder.writeBean(stored);
        assertEquals("", stored.get("phone"));
    }

    @Test
    void newRecordsGetTheValueOfUntouchedInputs() throws Exception {
        Map<String, Object> created = new HashMap<>();
        ReflectionService<String> reflection = reflectionOf(created);
        var binder = new Binder<>(Object.class);
        dataBinder.bindComponent(new Checkbox(), "active", CheckboxField.<Object, String, Object>builder().build(), created, binder, reflection);
        binder.setBean(created);
        binder.writeBean(created);
        assertEquals(false, created.get("active"), "the column may not allow null");
    }

    private static ReflectionService<String> reflectionOf(Map<String, Object> record) {
        ReflectionService<String> reflection = Mockito.mock();
        Mockito.when(reflection.getValue(Mockito.same(record), Mockito.anyString())).thenAnswer(call -> record.get(call.<String>getArgument(1)));
        Mockito.doAnswer(call -> record.put(call.getArgument(1), call.getArgument(2)))
                .when(reflection).setValue(Mockito.same(record), Mockito.anyString(), Mockito.any());
        return reflection;
    }

    @Test
    void requireRouteRejectsWrongRouteTypeWithDescriptiveError() {
        GridRoute<Object, String, Object> wrongRoute = Mockito.mock();

        IllegalStateException failure = assertThrows(IllegalStateException.class, () ->
                VortexRouteFactory.requireRoute(wrongRoute, KanbanRoute.class, new KanbanFactory<>()));
        assertTrue(failure.getMessage().contains("KanbanFactory"), failure.getMessage());
        assertTrue(failure.getMessage().contains("KanbanRoute"), failure.getMessage());
        assertTrue(failure.getMessage().contains("GridRoute"), failure.getMessage());
    }
}
