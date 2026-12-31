package com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.functions;

import com.github.appreciated.vortex_forge.core.config.model.Field;
import com.github.appreciated.vortex_forge.core.config.model.Selects;
import com.github.appreciated.vortex_forge.core.config.model.fields.SelectField;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.VortexFieldFactory;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.select.Select;

import java.util.*;

public class SelectFieldFactory<ModelClass, FieldType, RepositoryType> implements VortexFieldFactory<ModelClass, FieldType, RepositoryType> {

    @Override
    public Component createComponent(RepositoryType table, FieldType field, Field<ModelClass, FieldType, RepositoryType> dataStoreField, VortexContext<ModelClass, FieldType, RepositoryType> context) {
        Selects selects = context.configService().configuration().selects();
        Select<?> select = new Select<>();

        SelectField<ModelClass, FieldType, RepositoryType> sf = (SelectField<ModelClass, FieldType, RepositoryType>) dataStoreField;
        String selectName = sf.values();
        Map<?, String> selectConfig = selects.configs().get(selectName);

        if (selectConfig == null) {
            throw new IllegalStateException("selectConfig must not be null");
        }

        Set<?> keySet = selectConfig.keySet();
        select.setItems(new ArrayList(keySet));
        select.setItemLabelGenerator(item -> select.getTranslation(selectConfig.get(item)));

        return select;
    }
}
