package com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.functions.component;

import tools.jackson.databind.node.JsonNodeFactory;
import com.github.appreciated.vortex_forge.core.annotation.NoCoverage;
import com.github.appreciated.vortex_forge.core.config.model.Field;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.VortexFieldFactory;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.textfield.PasswordField;

import java.util.Collection;
import java.util.List;

public class PasswordFieldFactory<ModelClass, FieldType, RepositoryType> implements VortexFieldFactory<ModelClass, FieldType, RepositoryType> {

    @Override
    public Component createComponent(RepositoryType table, FieldType field, Field<ModelClass, FieldType, RepositoryType> dataStoreField, VortexContext<ModelClass, FieldType, RepositoryType> context) {
        PasswordField input = new PasswordField();
        input.getElement().setPropertyJson("i18n", JsonNodeFactory.instance.objectNode().put("reveal", input.getTranslation("form.password.show")));
        return input;
    }

    @NoCoverage
    @Override
    public Collection<Class<?>> getExpectedJavaTypes() {
        return List.of(String.class);
    }
}
