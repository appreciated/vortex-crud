package com.github.appreciated.vortex_forge.core.config.model.fields;

import com.github.appreciated.vortex_forge.core.annotation.NoCoverage;
import com.github.appreciated.vortex_forge.core.config.model.Field;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.VortexFieldFactory;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.binder.Validator;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

import java.util.Collection;
import java.util.List;

@Accessors(fluent = true)
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Getter
public class UrlField<ModelClass, FieldType, RepositoryType> implements Field<ModelClass, FieldType, RepositoryType> {
    public static final int DEFAULT_MAX_LENGTH = 2048;

    private List<Validator<?>> validators;
    private boolean required;
    private List<String> writeRoles;
    private List<String> readOnlyRoles;
    @Builder.Default
    private int maxLength = DEFAULT_MAX_LENGTH;
    @Builder.Default
    private VortexFieldFactory<ModelClass, FieldType, RepositoryType> factory = new Factory<>();

    public static class Factory<ModelClass, FieldType, RepositoryType> implements VortexFieldFactory<ModelClass, FieldType, RepositoryType> {
        @Override
        public Component createComponent(RepositoryType table, FieldType field, Field<ModelClass, FieldType, RepositoryType> dataStoreField, VortexContext<ModelClass, FieldType, RepositoryType> context) {
            TextField input = new TextField();
            input.setPlaceholder("https://");
            input.setPattern("^https?://.+");
            input.getElement().setAttribute("inputmode", "url");
            int max = dataStoreField instanceof UrlField<?, ?, ?> uf && uf.maxLength() > 0 ? uf.maxLength() : DEFAULT_MAX_LENGTH;
            input.setMaxLength(max);
            return input;
        }

        @NoCoverage
        @Override
        public Collection<Class<?>> getExpectedJavaTypes() {
            return List.of(String.class);
        }
    }
}
