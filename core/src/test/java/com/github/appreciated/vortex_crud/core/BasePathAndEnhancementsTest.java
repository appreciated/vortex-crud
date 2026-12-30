package com.github.appreciated.vortex_crud.core;

import com.github.appreciated.vortex_crud.core.config.VortexCrudPathToRouteResolver;
import com.github.appreciated.vortex_crud.core.config.model.Application;
import com.github.appreciated.vortex_crud.core.config.model.FormValidator;
import com.github.appreciated.vortex_crud.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_crud.core.config.model.fields.CodeField;
import com.github.appreciated.vortex_crud.core.config.model.fields.ColorField;
import com.github.appreciated.vortex_crud.core.config.model.fields.CurrencyField;
import com.github.appreciated.vortex_crud.core.config.model.fields.DurationField;
import com.github.appreciated.vortex_crud.core.config.model.fields.PhoneField;
import com.github.appreciated.vortex_crud.core.config.model.fields.RatingField;
import com.github.appreciated.vortex_crud.core.config.model.fields.SliderField;
import com.github.appreciated.vortex_crud.core.config.model.fields.TimeField;
import com.github.appreciated.vortex_crud.core.config.model.fields.UrlField;
import com.github.appreciated.vortex_crud.core.entity.VortexCrudDataStoreUtilStrategy;
import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_crud.core.ui.factories.route.VortexCrudRouteFactory;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.component.timepicker.TimePicker;
import com.vaadin.flow.data.binder.ValidationResult;
import com.vaadin.flow.data.binder.Validator;
import com.vaadin.flow.data.binder.ValueContext;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

class BasePathAndEnhancementsTest {

    @Test
    void applicationBasePathNormalizesAndPrefixes() {
        Application<Object, String, Object> app = Application.<Object, String, Object>builder()
                .applicationName("app.name")
                .basePath("/admin/crud/")
                .routes(new LinkedHashMap<>())
                .build();

        assertEquals("admin/crud", app.normalizedBasePath());
        assertEquals("admin/crud/tasks", app.prefixedPath("tasks"));
        assertEquals("admin/crud/tasks", app.prefixedPath("/tasks"));
        assertEquals("admin/crud", app.prefixedPath(""));
    }

    @Test
    void pathResolverStripsAndReappliesBasePath() {
        Map<String, RouteRenderer<?, ?, ?>> routes = new LinkedHashMap<>();
        RouteRenderer<?, ?, ?> dashboard = Mockito.mock(RouteRenderer.class);
        when(dashboard.factory()).thenReturn(Mockito.mock(VortexCrudRouteFactory.class));
        routes.put("dashboard", dashboard);
        VortexCrudDataStoreUtilStrategy util = Mockito.mock(VortexCrudDataStoreUtilStrategy.class);

        VortexCrudPathToRouteResolver resolver = new VortexCrudPathToRouteResolver(
                "admin/dashboard", routes, util, null, "admin");

        assertEquals(0, resolver.determineViewIndex());
        assertEquals("admin/dashboard", resolver.buildPathUpToIndex(0, null));
        assertEquals("admin/dashboard/42", resolver.buildPathUpToIndex(0, "42"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void formValidatorsCheckCrossFieldAndConditionalRules() {
        ReflectionService<String> reflection = Mockito.mock(ReflectionService.class);
        when(reflection.getValue(any(), anyString())).thenAnswer(inv -> ((Map<String, Object>) inv.getArgument(0)).get(inv.getArgument(1)));

        var afterRule = FormValidator.<Map<String, Object>, String>afterOrEqual("end", "start", "err.date-order");
        var reqWhenRule = FormValidator.<Map<String, Object>, String>requiredWhen("status", "closed", "reason", "err.reason-required");

        Map<String, Object> invalid = Map.of(
                "start", LocalDate.of(2026, 6, 10),
                "end", LocalDate.of(2026, 6, 5),
                "status", "closed",
                "reason", "   ");

        HookValidationException afterEx = assertThrows(HookValidationException.class, () -> afterRule.validate(invalid, reflection));
        assertEquals("err.date-order", afterEx.getMessage());
        assertEquals("err.date-order", afterEx.getFieldErrors().get("end"));

        HookValidationException reqEx = assertThrows(HookValidationException.class, () -> reqWhenRule.validate(invalid, reflection));
        assertEquals("err.reason-required", reqEx.getMessage());
        assertEquals("err.reason-required", reqEx.getFieldErrors().get("reason"));

        Map<String, Object> valid = Map.of(
                "start", LocalDate.of(2026, 6, 5),
                "end", LocalDate.of(2026, 6, 10),
                "status", "closed",
                "reason", "Completed");

        assertDoesNotThrow(() -> afterRule.validate(valid, reflection));
        assertDoesNotThrow(() -> reqWhenRule.validate(valid, reflection));
    }

    @Test
    @SuppressWarnings("unchecked")
    void additionalFieldTypesCreateExpectedComponentsAndValidators() {
        assertInstanceOf(TimePicker.class, new TimeField<>().factory().createComponent(null, null, TimeField.builder().build(), null));
        assertNotNull(new DurationField<>().factory().createComponent(null, null, DurationField.builder().unit("min").build(), null));
        assertNotNull(new CurrencyField<>().factory().createComponent(null, null, CurrencyField.builder().symbol("€").build(), null));
        assertInstanceOf(TextField.class, new PhoneField<>().factory().createComponent(null, null, PhoneField.builder().build(), null));

        UrlField<Object, String, Object> urlField = UrlField.<Object, String, Object>builder().build();
        TextField urlInput = assertInstanceOf(TextField.class, urlField.factory().createComponent(null, null, urlField, null));
        assertEquals(UrlField.DEFAULT_MAX_LENGTH, urlInput.getMaxLength());

        assertInstanceOf(ColorField.ColorPickerField.class, new ColorField<>().factory().createComponent(null, null, ColorField.builder().build(), null));
        assertInstanceOf(RatingField.StarRatingField.class, new RatingField<>().factory().createComponent(null, null, RatingField.builder().maxStars(5).build(), null));
        assertInstanceOf(SliderField.RangeSliderField.class, new SliderField<>().factory().createComponent(null, null, SliderField.builder().min(0).max(10).step(1).build(), null));

        CodeField<Object, String, Object> jsonCodeField = CodeField.<Object, String, Object>json().build();
        assertNotNull(jsonCodeField.factory().createComponent(null, null, jsonCodeField, null));
        Validator<String> jsonValidator = (Validator<String>) jsonCodeField.validators().get(0);
        ValidationResult ok = jsonValidator.apply("{\"a\":1}", new ValueContext());
        ValidationResult bad = jsonValidator.apply("{not json", new ValueContext());
        assertFalse(ok.isError());
        assertTrue(bad.isError());
    }
}
