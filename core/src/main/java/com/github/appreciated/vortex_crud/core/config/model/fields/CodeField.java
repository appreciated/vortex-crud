package com.github.appreciated.vortex_crud.core.config.model.fields;

import com.github.appreciated.vortex_crud.core.annotation.NoCoverage;
import com.github.appreciated.vortex_crud.core.config.model.Field;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.core.ui.factories.form.elements.fields.VortexCrudFieldFactory;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.data.binder.ValidationResult;
import com.vaadin.flow.data.binder.Validator;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Monospace code/structured-text field with spellcheck disabled and optional language tag.
 * When {@code language} is {@code "json"} (or via {@link #json()}), JSON syntax is validated automatically.
 */
@Accessors(fluent = true)
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Getter
public class CodeField<ModelClass, FieldType, RepositoryType> implements Field<ModelClass, FieldType, RepositoryType> {
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private List<Validator<?>> validators;
    private boolean required;
    private List<String> writeRoles;
    private List<String> readOnlyRoles;
    private String language;
    private String placeholder;
    @Builder.Default
    private int minRows = 8;
    @Builder.Default
    private VortexCrudFieldFactory<ModelClass, FieldType, RepositoryType> factory = new Factory<>();

    /** Convenience builder preset for JSON fields with automatic syntax validation. */
    public static <ModelClass, FieldType, RepositoryType> CodeFieldBuilder<ModelClass, FieldType, RepositoryType> json() {
        return CodeField.<ModelClass, FieldType, RepositoryType>builder()
                .language("json")
                .minRows(6)
                .placeholder("{\"key\": \"value\"}");
    }

    @Override
    public List<Validator<?>> validators() {
        if (!"json".equalsIgnoreCase(language)) {
            return validators;
        }
        List<Validator<?>> result = new ArrayList<>();
        if (validators != null) {
            result.addAll(validators);
        }
        result.add((Validator<String>) (value, ctx) -> {
            if (value == null || value.isBlank()) {
                return ValidationResult.ok();
            }
            try {
                OBJECT_MAPPER.readTree(value);
                return ValidationResult.ok();
            } catch (Exception e) {
                return ValidationResult.error("Invalid JSON: " + (e.getMessage() != null ? e.getMessage() : "syntax error"));
            }
        });
        return result;
    }

    public static class Factory<ModelClass, FieldType, RepositoryType> implements VortexCrudFieldFactory<ModelClass, FieldType, RepositoryType> {
        @Override
        public Component createComponent(RepositoryType table, FieldType field, Field<ModelClass, FieldType, RepositoryType> dataStoreField, VortexCrudContext<ModelClass, FieldType, RepositoryType> context) {
            TextArea area = new TextArea();
            area.setWidthFull();
            area.getStyle().set("font-family", "ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace");
            area.getElement().setAttribute("spellcheck", "false");
            if (dataStoreField instanceof CodeField<?, ?, ?> cf) {
                if (cf.language() != null && !cf.language().isBlank()) {
                    area.getElement().setAttribute("data-code-language", cf.language());
                }
                if (cf.placeholder() != null) {
                    area.setPlaceholder(cf.placeholder());
                }
                if (cf.minRows() > 0) {
                    area.setMinRows(cf.minRows());
                }
            }
            return area;
        }

        @NoCoverage
        @Override
        public Collection<Class<?>> getExpectedJavaTypes() {
            return List.of(String.class);
        }
    }
}
