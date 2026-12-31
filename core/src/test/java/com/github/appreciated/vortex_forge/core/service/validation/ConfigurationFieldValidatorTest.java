package com.github.appreciated.vortex_forge.core.service.validation;

import com.github.appreciated.vortex_forge.core.config.model.StaticRouteFilter;
import com.github.appreciated.vortex_forge.core.config.model.GridRoute;
import com.github.appreciated.vortex_forge.core.config.model.FormElement;
import com.github.appreciated.vortex_forge.core.config.model.Application;
import com.github.appreciated.vortex_forge.core.config.model.DataStoreConfig;
import com.github.appreciated.vortex_forge.core.config.model.Field;
import com.github.appreciated.vortex_forge.core.config.model.FormRoute;
import com.github.appreciated.vortex_forge.core.config.model.fields.DateField;
import com.github.appreciated.vortex_forge.core.config.model.fields.EmailField;
import com.github.appreciated.vortex_forge.core.config.model.fields.FileField;
import com.github.appreciated.vortex_forge.core.config.model.fields.ImageField;
import com.github.appreciated.vortex_forge.core.config.model.fields.MarkDownField;
import com.github.appreciated.vortex_forge.core.config.model.fields.MultiSelectValueField;
import com.github.appreciated.vortex_forge.core.config.model.fields.NumericIdField;
import com.github.appreciated.vortex_forge.core.config.model.fields.PasswordField;
import com.github.appreciated.vortex_forge.core.config.model.fields.PdfField;
import com.github.appreciated.vortex_forge.core.config.model.fields.TextField;
import com.github.appreciated.vortex_forge.core.config.model.fields.VideoField;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.entity.reflection.FieldTypeValidator;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

class ConfigurationFieldValidatorTest {

    static class SampleModel {
        private Long id;
        private String title;
        private String email;
        private String password;
        private String markdown;
        private String filePath;
        private Set<String> tags;
        private String wronglyTypedDate;
    }

    @Test
    void testStartupValidationInvokesFieldTypeValidatorForAllDataStoreFields() {
        List<String> validatedFields = new ArrayList<>();
        List<String> incompatibleFields = new ArrayList<>();

        FieldTypeValidator<String> trackingValidator = new FieldTypeValidator<>() {
            @Override
            public Class<?> getFieldType(Object modelClass, String fieldName) {
                try {
                    Class<?> clazz = modelClass instanceof Class ? (Class<?>) modelClass : modelClass.getClass();
                    return clazz.getDeclaredField(fieldName).getType();
                } catch (NoSuchFieldException e) {
                    return null;
                }
            }

            @Override
            public boolean isCompatible(Object modelClass, String fieldName, Field<?, String, ?> field) {
                validatedFields.add(fieldName);
                boolean compatible = FieldTypeValidator.super.isCompatible(modelClass, fieldName, field);
                if (!compatible) {
                    incompatibleFields.add(fieldName);
                }
                return compatible;
            }
        };

        @SuppressWarnings("unchecked")
        VortexDataStore<String, SampleModel> dataStore = Mockito.mock(VortexDataStore.class);
        when(dataStore.getModelClass()).thenReturn(SampleModel.class);

        DataStoreConfig<SampleModel, String, Object> dataStoreConfig = DataStoreConfig.<SampleModel, String, Object>builder()
                .dataStoreInstance(dataStore)
                .fields(Map.of(
                        "id", NumericIdField.<SampleModel, String, Object>builder().build(),
                        "title", TextField.<SampleModel, String, Object>builder().build(),
                        "email", EmailField.<SampleModel, String, Object>builder().build(),
                        "password", PasswordField.<SampleModel, String, Object>builder().build(),
                        "markdown", MarkDownField.<SampleModel, String, Object>builder().build(),
                        "filePath", FileField.<SampleModel, String, Object>builder().build(),
                        "tags", MultiSelectValueField.<SampleModel, String, Object>builder().values("tags").build(),
                        "wronglyTypedDate", DateField.<SampleModel, String, Object>builder().build()
                ))
                .build();

        FormRoute<SampleModel, String, Object> route = FormRoute.<SampleModel, String, Object>builder()
                .titleField("title")
                .fields(List.of())
                .build();
        route.dataStoreConfig(dataStoreConfig);

        Application<SampleModel, String, Object> app = Application.<SampleModel, String, Object>builder()
                .applicationName("test.app")
                .routes(Map.of("samples", route))
                .build();

        ConfigurationFieldValidator validator = new ConfigurationFieldValidator(trackingValidator);
        var invalid = assertThrows(IllegalStateException.class, () -> validator.validate(app));
        assertTrue(invalid.getMessage().contains("wronglyTypedDate"), invalid.getMessage());

        assertEquals(8, validatedFields.size(), "All configured fields in DataStoreConfig should be validated");
        assertEquals(List.of("wronglyTypedDate"), incompatibleFields,
                "Only wronglyTypedDate should be flagged as incompatible");
    }

    @Test
    void namesOfMissingFieldsAreReported() {
        VortexDataStore<String, SampleModel> dataStore = Mockito.mock();
        when(dataStore.getModelClass()).thenReturn(SampleModel.class);
        var config = DataStoreConfig.<SampleModel, String, Object>builder().dataStoreInstance(dataStore)
                .fields(Map.of("title", TextField.<SampleModel, String, Object>builder().build())).build();
        var form = FormRoute.<SampleModel, String, Object>builder().titleField("title").fields(List.of(
                FormElement.<SampleModel, String, Object>builder().field("title").label("title").build(),
                FormElement.<SampleModel, String, Object>builder().field("email").label("email").build())).build();
        var grid = GridRoute.<SampleModel, String, Object>builder().dataStoreConfig(config).title("samples").titleField("titel").searchField("title")
                .filters(List.of(new StaticRouteFilter<>("stauts", "open"))).form(form).build();
        var app = Application.<SampleModel, String, Object>builder().applicationName("test.app").routes(Map.of("samples", grid)).build();
        Set<String> fields = Set.of("title", "email");
        FieldTypeValidator<String> validator = (model, field) -> fields.contains(field) ? String.class : null;

        List<String> errors = new ConfigurationFieldValidator(validator).validateAndCollectErrors(app);

        assertEquals(3, errors.size(), errors.toString());
        for (String field : List.of("'titel' in GridRoute.titleField", "'stauts' in GridRoute.filters", "'email' in FormRoute.fields")) {
            assertTrue(errors.stream().anyMatch(error -> error.contains(field)), field + " in " + errors);
        }
    }

    @Test
    void testExpectedJavaTypesForAllUpdatedFactories() {
        assertTrue(EmailField.builder().build().factory().getExpectedJavaTypes().contains(String.class));
        assertTrue(PasswordField.builder().build().factory().getExpectedJavaTypes().contains(String.class));
        assertTrue(MarkDownField.builder().build().factory().getExpectedJavaTypes().contains(String.class));
        assertTrue(FileField.builder().build().factory().getExpectedJavaTypes().contains(String.class));
        assertTrue(ImageField.builder().build().factory().getExpectedJavaTypes().contains(String.class));
        assertTrue(PdfField.builder().build().factory().getExpectedJavaTypes().contains(String.class));
        assertTrue(VideoField.builder().build().factory().getExpectedJavaTypes().contains(String.class));
        assertTrue(NumericIdField.builder().build().factory().getExpectedJavaTypes().contains(Number.class));
        assertTrue(MultiSelectValueField.builder().values("t").build().factory().getExpectedJavaTypes().contains(Set.class));
    }

    @Test
    void testFormatMismatchMessageUsesSimpleClassNames() {
        FieldTypeValidator<String> validator = (modelClass, fieldName) -> String.class;
        Field<?, String, ?> dateField = DateField.<Object, String, Object>builder().build();

        FieldTypeValidator.FieldTypeMismatchException ex = assertThrows(
                FieldTypeValidator.FieldTypeMismatchException.class,
                () -> validator.validateOrThrow(SampleModel.class, "wronglyTypedDate", dateField)
        );

        assertTrue(ex.getMessage().contains("[LocalDate]"),
                "Expected formatted simple class name [LocalDate], got: " + ex.getMessage());
        assertFalse(ex.getMessage().contains("class java.time.LocalDate"),
                "Should not leak raw Class.toString() format");
    }
}
