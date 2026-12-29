package com.github.appreciated.vortex_crud.core.ui.factories.form;

import com.github.appreciated.vortex_crud.core.config.model.GridRoute;
import com.github.appreciated.vortex_crud.core.config.model.KanbanRoute;
import com.github.appreciated.vortex_crud.core.config.model.fields.CheckboxField;
import com.github.appreciated.vortex_crud.core.config.model.fields.TextField;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_crud.core.ui.factories.route.VortexCrudRouteFactory;
import com.github.appreciated.vortex_crud.core.ui.factories.route.kanban.KanbanFactory;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.data.binder.Binder;
import com.vaadin.flow.data.binder.ValidationResult;
import com.vaadin.flow.data.binder.Validator;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;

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
    void requireRouteRejectsWrongRouteTypeWithDescriptiveError() {
        GridRoute<Object, String, Object> wrongRoute = Mockito.mock();

        IllegalStateException failure = assertThrows(IllegalStateException.class, () ->
                VortexCrudRouteFactory.requireRoute(wrongRoute, KanbanRoute.class, new KanbanFactory<>()));
        assertTrue(failure.getMessage().contains("KanbanFactory"), failure.getMessage());
        assertTrue(failure.getMessage().contains("KanbanRoute"), failure.getMessage());
        assertTrue(failure.getMessage().contains("GridRoute"), failure.getMessage());
    }
}
