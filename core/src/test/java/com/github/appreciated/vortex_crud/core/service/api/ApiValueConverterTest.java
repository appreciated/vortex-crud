package com.github.appreciated.vortex_crud.core.service.api;

import com.github.appreciated.vortex_crud.core.config.model.Application;
import com.github.appreciated.vortex_crud.core.config.model.Field;
import com.github.appreciated.vortex_crud.core.config.model.FieldValidator;
import com.github.appreciated.vortex_crud.core.config.model.Selects;
import com.github.appreciated.vortex_crud.core.config.model.fields.CheckboxField;
import com.github.appreciated.vortex_crud.core.config.model.fields.DateField;
import com.github.appreciated.vortex_crud.core.config.model.fields.EmailField;
import com.github.appreciated.vortex_crud.core.config.model.fields.IntegerField;
import com.github.appreciated.vortex_crud.core.config.model.fields.MultiSelectValueField;
import com.github.appreciated.vortex_crud.core.config.model.fields.ReferenceField;
import com.github.appreciated.vortex_crud.core.config.model.fields.SelectField;
import com.github.appreciated.vortex_crud.core.config.model.fields.TextField;
import com.github.appreciated.vortex_crud.core.entity.VortexCrudDataStoreUtilStrategy;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.service.TranslationService;
import com.github.appreciated.vortex_crud.core.service.VortexCrudConfigService;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.core.testsupport.MapReflectionService;
import com.github.appreciated.vortex_crud.core.ui.factories.form.elements.fields.functions.ReferenceFieldValueStrategy;
import com.vaadin.flow.data.binder.ValidationResult;
import com.vaadin.flow.data.binder.Validator;
import jakarta.validation.constraints.Size;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ApiValueConverterTest {

    enum Status { OPEN, DONE }

    static class SampleBean {
        @Size(min = 3)
        private String title;
    }

    private VortexCrudContext<Object, String, Object> context;
    private TranslationService translationService;
    private ReferenceFieldValueStrategy referenceStrategy;
    private ApiValueConverter<Object, String, Object> converter;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        context = mock(VortexCrudContext.class);
        translationService = mock(TranslationService.class);
        referenceStrategy = mock(ReferenceFieldValueStrategy.class);
        VortexCrudConfigService<Object, String, Object> configService = mock(VortexCrudConfigService.class);
        Application<Object, String, Object> app = mock(Application.class);

        LinkedHashMap<Object, String> statusOptions = new LinkedHashMap<>();
        statusOptions.put(Status.OPEN, "status.open");
        statusOptions.put(Status.DONE, "status.done");
        Selects selects = Selects.builder().configs(Map.of("status", statusOptions)).build();

        when(context.reflectionService()).thenReturn(new MapReflectionService());
        when(context.translationService()).thenReturn(translationService);
        when(context.referenceFieldValueStrategy()).thenReturn(referenceStrategy);
        when(context.dataStoreUtil()).thenReturn(mock(VortexCrudDataStoreUtilStrategy.class));
        when(context.configService()).thenReturn(configService);
        when(configService.configuration()).thenReturn(app);
        when(app.selects()).thenReturn(selects);

        converter = new ApiValueConverter<>(context);
    }

    @Test
    @SuppressWarnings("unchecked")
    void toPlainConvertsAllFieldTypes() {
        assertNull(converter.toPlain(attr("t", ApiFieldType.TEXT, textField(), String.class, false), null));
        assertEquals(42, converter.toPlain(attr("i", ApiFieldType.INTEGER, intField(), Integer.class, false), 42));
        assertEquals("42", converter.toPlain(attr("i", ApiFieldType.ID, intField(), String.class, false), "42"));
        assertEquals("hello", converter.toPlain(attr("t", ApiFieldType.TEXT, textField(), String.class, false), "hello"));
        assertEquals("2026-03-01", converter.toPlain(attr("d", ApiFieldType.DATE, DateField.<Object, String, Object>builder().build(), LocalDate.class, false), LocalDate.of(2026, 3, 1)));
        assertEquals(true, converter.toPlain(attr("b", ApiFieldType.BOOLEAN, CheckboxField.<Object, String, Object>builder().build(), Boolean.class, false), 1));
        assertEquals(false, converter.toPlain(attr("b", ApiFieldType.BOOLEAN, CheckboxField.<Object, String, Object>builder().build(), Boolean.class, false), 0));
        assertEquals(true, converter.toPlain(attr("b", ApiFieldType.BOOLEAN, CheckboxField.<Object, String, Object>builder().build(), Boolean.class, false), true));
        assertEquals("OPEN", converter.toPlain(attr("s", ApiFieldType.SELECT, selectField(), Status.class, false), Status.OPEN));
        assertEquals("raw", converter.toPlain(attr("s", ApiFieldType.SELECT, selectField(), String.class, false), "raw"));
        assertEquals(List.of("DONE", "OPEN"), converter.toPlain(attr("sl", ApiFieldType.SELECT_LIST, multiSelectField(), Set.class, false), List.of(Status.OPEN, Status.DONE)));

        VortexCrudDataStore<String, Map<String, Object>> refStore = mock(VortexCrudDataStore.class);
        when(refStore.getModelClass()).thenReturn((Class) Map.class);
        ReferenceField<Object, String, Object> refField = ReferenceField.<Object, String, Object>builder().field("id").searchField("name").dataStore((VortexCrudDataStore) refStore).build();
        var refAttr = attr("ref", ApiFieldType.REFERENCE, refField, Object.class, false);
        assertEquals(7, converter.toPlain(refAttr, Map.of("id", 7)));
        assertEquals("abc", converter.toPlain(refAttr, "abc"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void toFormValueParsesValidInputsAndRejectsInvalidOnes() {
        assertNull(converter.toFormValue(attr("t", ApiFieldType.TEXT, textField(), String.class, false), null));
        assertEquals("hi", converter.toFormValue(attr("t", ApiFieldType.TEXT, textField(), String.class, false), "hi"));
        assertEquals(5, converter.toFormValue(attr("i", ApiFieldType.INTEGER, intField(), Integer.class, false), "5"));
        assertThrows(IllegalArgumentException.class, () -> converter.toFormValue(attr("i", ApiFieldType.INTEGER, intField(), Integer.class, false), "5.5"));
        assertEquals(2.5, converter.toFormValue(attr("d", ApiFieldType.DOUBLE, intField(), Double.class, false), "2.5"));
        assertEquals(new BigDecimal("12.34"), converter.toFormValue(attr("dec", ApiFieldType.DECIMAL, intField(), BigDecimal.class, false), "12.34"));
        assertEquals(true, converter.toFormValue(attr("b", ApiFieldType.BOOLEAN, CheckboxField.<Object, String, Object>builder().build(), Boolean.class, false), "true"));
        assertEquals(false, converter.toFormValue(attr("b", ApiFieldType.BOOLEAN, CheckboxField.<Object, String, Object>builder().build(), Boolean.class, false), false));
        assertThrows(IllegalArgumentException.class, () -> converter.toFormValue(attr("b", ApiFieldType.BOOLEAN, CheckboxField.<Object, String, Object>builder().build(), Boolean.class, false), "yes"));
        assertEquals(LocalDate.of(2026, 4, 1), converter.toFormValue(attr("dt", ApiFieldType.DATE, DateField.<Object, String, Object>builder().build(), LocalDate.class, false), "2026-04-01"));
        assertThrows(IllegalArgumentException.class, () -> converter.toFormValue(attr("dt", ApiFieldType.DATE, DateField.<Object, String, Object>builder().build(), LocalDate.class, false), "not-a-date"));
        assertEquals(LocalDateTime.of(2026, 4, 1, 9, 30), converter.toFormValue(attr("dtm", ApiFieldType.DATE_TIME, textField(), LocalDateTime.class, false), "2026-04-01T09:30:00"));
        assertEquals(Status.OPEN, converter.toFormValue(attr("s", ApiFieldType.SELECT, selectField(), Status.class, false), "OPEN"));
        assertThrows(IllegalArgumentException.class, () -> converter.toFormValue(attr("s", ApiFieldType.SELECT, selectField(), Status.class, false), "UNKNOWN"));
        assertEquals(Set.of(Status.OPEN, Status.DONE), converter.toFormValue(attr("sl", ApiFieldType.SELECT_LIST, multiSelectField(), Set.class, false), List.of("OPEN", "DONE")));
        assertThrows(IllegalArgumentException.class, () -> converter.toFormValue(attr("id", ApiFieldType.ID, intField(), Integer.class, false), 1));
        assertThrows(IllegalArgumentException.class, () -> converter.toFormValue(attr("f", ApiFieldType.FILE, textField(), String.class, false), "x"));

        VortexCrudDataStore<String, Object> refStore = mock(VortexCrudDataStore.class);
        when(refStore.parseId("10")).thenReturn(10);
        when(refStore.getRecordById(10)).thenReturn(Map.of("id", 10));
        when(refStore.parseId("99")).thenReturn(99);
        when(refStore.getRecordById(99)).thenReturn(null);
        when(referenceStrategy.prepareValueForEntity(any(), eq(10), any())).thenReturn("prepared-10");
        ReferenceField<Object, String, Object> refField = ReferenceField.<Object, String, Object>builder().field("id").searchField("name").dataStore(refStore).build();
        var refAttr = attr("ref", ApiFieldType.REFERENCE, refField, Object.class, false);
        assertEquals("prepared-10", converter.toFormValue(refAttr, 10));
        assertThrows(IllegalArgumentException.class, () -> converter.toFormValue(refAttr, 99));
        assertEquals(10, converter.toFilterValue(refAttr, "10"));
        assertEquals(7L, converter.toFilterValue(attr("i", ApiFieldType.INTEGER, intField(), Long.class, false), "7"));
    }

    @Test
    void toModelHandlesNumbersBooleansAndNulls() {
        assertNull(converter.toModel(attr("i", ApiFieldType.INTEGER, intField(), Long.class, false), null));
        assertEquals("x", converter.toModel(attr("t", ApiFieldType.TEXT, textField(), null, false), "x"));
        assertEquals(5L, converter.toModel(attr("i", ApiFieldType.INTEGER, intField(), long.class, false), 5));
        assertEquals(1, converter.toModel(attr("b", ApiFieldType.BOOLEAN, CheckboxField.<Object, String, Object>builder().build(), Integer.class, false), true));
        assertEquals(0, converter.toModel(attr("b", ApiFieldType.BOOLEAN, CheckboxField.<Object, String, Object>builder().build(), Integer.class, false), false));
        assertEquals("keep", converter.toModel(attr("t", ApiFieldType.TEXT, textField(), String.class, false), "keep"));
    }

    @Test
    void validateChecksRequiredPrimitiveEmailBeanAndCustomValidators() {
        // Required empty checks (blank text, unchecked checkbox, empty collection)
        assertEquals(Optional.of("is required"), converter.validate(attr("title", ApiFieldType.TEXT, textField(), String.class, true), null, SampleBean.class));
        assertEquals(Optional.of("is required"), converter.validate(attr("flag", ApiFieldType.BOOLEAN, CheckboxField.<Object, String, Object>builder().build(), Boolean.class, true), false, SampleBean.class));
        assertEquals(Optional.of("is required"), converter.validate(attr("tags", ApiFieldType.SELECT_LIST, multiSelectField(), Set.class, true), List.of(), SampleBean.class));
        assertEquals(Optional.of("is required"), converter.validate(attr("count", ApiFieldType.INTEGER, intField(), int.class, false), null, SampleBean.class));

        // Bean validation (@Size(min = 3) on SampleBean.title)
        assertTrue(converter.validate(attr("title", ApiFieldType.TEXT, textField(), String.class, false), "ab", SampleBean.class).isPresent());
        assertTrue(converter.validate(attr("title", ApiFieldType.TEXT, textField(), String.class, false), "abcd", SampleBean.class).isEmpty());

        // EmailField validation
        var emailAttr = attr("email", ApiFieldType.TEXT, EmailField.<Object, String, Object>builder().build(), String.class, false);
        assertEquals(Optional.of("must be an email address"), converter.validate(emailAttr, "not-an-email", Object.class));
        assertTrue(converter.validate(emailAttr, "user@example.com", Object.class).isEmpty());

        // Custom FieldValidator and plain Vaadin Validator
        when(translationService.getTranslation(eq("err.too.short"), any(Locale.class), any(Object[].class))).thenReturn("Translated error");
        TextField<Object, String, Object> withI18n = TextField.<Object, String, Object>builder()
                .validators(List.of(new FieldValidator<String>(v -> v != null && v.startsWith("A"), "err.too.short")))
                .build();
        assertEquals(Optional.of("Translated error"), converter.validate(attr("x", ApiFieldType.TEXT, withI18n, String.class, false), "B", Object.class));
        assertTrue(converter.validate(attr("x", ApiFieldType.TEXT, withI18n, String.class, false), "Alpha", Object.class).isEmpty());

        Validator<String> plain = (v, ctx) -> "ok".equals(v) ? ValidationResult.ok() : ValidationResult.error("plain error");
        TextField<Object, String, Object> withPlain = TextField.<Object, String, Object>builder()
                .validators(List.of(plain))
                .build();
        assertEquals(Optional.of("plain error"), converter.validate(attr("x", ApiFieldType.TEXT, withPlain, String.class, false), "bad", Object.class));
    }

    private TextField<Object, String, Object> textField() {
        return TextField.<Object, String, Object>builder().build();
    }

    private IntegerField<Object, String, Object> intField() {
        return IntegerField.<Object, String, Object>builder().build();
    }

    private SelectField<Object, String, Object> selectField() {
        return SelectField.<Object, String, Object>builder().values("status").build();
    }

    private MultiSelectValueField<Object, String, Object> multiSelectField() {
        return MultiSelectValueField.<Object, String, Object>builder().values("status").build();
    }

    private ApiAttribute<Object, String, Object> attr(String key, ApiFieldType type, Field<Object, String, Object> field, Class<?> modelType, boolean required) {
        return new ApiAttribute<>(key, type, false, required, key, field, modelType, List.of());
    }
}
