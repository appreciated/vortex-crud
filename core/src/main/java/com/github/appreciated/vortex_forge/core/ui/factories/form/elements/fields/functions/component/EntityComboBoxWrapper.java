package com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.functions.component;

import com.github.appreciated.vortex_forge.core.config.model.DynamicRouteFilter;
import com.github.appreciated.vortex_forge.core.data_provider.GenericFilterableDataProvider;
import com.github.appreciated.vortex_forge.core.config.model.Field;
import com.github.appreciated.vortex_forge.core.config.model.fields.ReferenceField;
import com.github.appreciated.vortex_forge.core.entity.VortexDataStoreUtilStrategy;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStoreFieldNameResolver;
import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.functions.ReferenceFieldValueStrategy;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HasLabel;
import com.vaadin.flow.component.HasValue;
import com.vaadin.flow.component.HasValue.ValueChangeEvent;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.shared.Registration;

import java.util.List;

public class EntityComboBoxWrapper<ModelClass, FieldType, RepositoryType> extends HorizontalLayout implements HasValue<ValueChangeEvent<Object>, Object>, HasLabel {

    private final ComboBox<Object> comboBox;
    private final VortexDataStore<FieldType, ?> dataStore;
    private final VortexDataStoreUtilStrategy dataStoreUtil;
    private final ReferenceFieldValueStrategy valueStrategy;
    private final FieldType searchField;
    private Object currentValue;
    private Object currentEntityValue;
    /** Refers to a record that can't be read, for example because it is in the trash. Saving the form must not remove it. */
    private Object unreadableValue;

    public EntityComboBoxWrapper(VortexDataStoreFieldNameResolver<FieldType> resolver,
                                 Field<ModelClass, FieldType, RepositoryType> dataStoreField,
                                 ReflectionService<FieldType> reflectionService,
                                 VortexDataStoreUtilStrategy dataStoreUtil,
                                 ReferenceFieldValueStrategy valueStrategy
    ) {
        ReferenceField<ModelClass, FieldType, RepositoryType> refField = (ReferenceField<ModelClass, FieldType, RepositoryType>) dataStoreField;
        this.dataStore = (VortexDataStore<FieldType, ?>) refField.dataStore();
        this.searchField = refField.searchField();
        this.dataStoreUtil = dataStoreUtil;
        this.valueStrategy = valueStrategy;
        this.comboBox = new ComboBox<>();

        comboBox.setItems(new GenericFilterableDataProvider<>(dataStore, refField.searchField(), List.of()));

        comboBox.setItemLabelGenerator(item -> refField.children().stream()
                .map(fieldId -> reflectionService.getString(item, fieldId))
                .reduce((o, o2) -> o + ", " + o2)
                .orElse("")
        );

        comboBox.addValueChangeListener(event -> {
            Object selectedEntity = event.getValue();
            unreadableValue = null;
            currentEntityValue = selectedEntity;
            if (selectedEntity != null) {
                String idString = dataStoreUtil.getId(selectedEntity);
                // Convert the ID string to the appropriate type (Integer, Long, etc.)
                if (idString != null) {
                    try {
                        currentValue = Integer.valueOf(idString);
                    } catch (NumberFormatException e) {
                        // If it's not an integer, try other types or keep as string
                        try {
                            currentValue = Long.valueOf(idString);
                        } catch (NumberFormatException ex) {
                            currentValue = idString;
                        }
                    }
                } else {
                    currentValue = null;
                }
            } else {
                currentValue = null;
                currentEntityValue = null;
            }
        });
        comboBox.setWidthFull();
        add(comboBox);
    }

    /**
     * Only offers records that have the same value as another input of the form. A selection that doesn't match
     * anymore after the user changed the other input is removed.
     */
    public void dependOn(HasValue<?, ?> other, FieldType matchingField) {
        comboBox.setItems(new GenericFilterableDataProvider<>(dataStore, searchField, List.of(new DynamicRouteFilter<>(matchingField,
                () -> other instanceof EntityComboBoxWrapper<?, ?, ?> reference ? reference.currentValue : other.getValue()))));
        other.addValueChangeListener(event -> {
            if (event.isFromClient()) {
                setValue(null);
            }
            comboBox.getDataProvider().refreshAll();
        });
    }

    public Component getComponent() {
        return comboBox;
    }

    @Override
    public Object getValue() {
        // Use strategy to determine what to return
        return unreadableValue != null ? unreadableValue : valueStrategy.prepareValueForEntity(currentEntityValue, currentValue, dataStoreUtil);
    }

    @Override
    public Registration addValueChangeListener(ValueChangeListener<? super ValueChangeEvent<Object>> listener) {
        return comboBox.addValueChangeListener(listener);
    }

    @Override
    public void setValue(Object value) {
        if (value != null) {
            // Use strategy to process the incoming value
            ReferenceFieldValueStrategy.ValueHolder holder = valueStrategy.processIncomingValue(value, dataStore, dataStoreUtil);
            currentEntityValue = holder.getEntityValue();
            currentValue = holder.getIdValue();
            comboBox.setValue(currentEntityValue);
            unreadableValue = currentEntityValue == null ? value : null;
        } else {
            comboBox.clear();
            unreadableValue = null;
            currentEntityValue = null;
            currentValue = null;
        }
    }

    @Override
    public void setReadOnly(boolean readOnly) {
        comboBox.setReadOnly(readOnly);
    }

    @Override
    public boolean isReadOnly() {
        return comboBox.isReadOnly();
    }

    @Override
    public void setRequiredIndicatorVisible(boolean requiredIndicatorVisible) {
        comboBox.setRequiredIndicatorVisible(requiredIndicatorVisible);
    }

    @Override
    public boolean isRequiredIndicatorVisible() {
        return comboBox.isRequiredIndicatorVisible();
    }

    @Override
    public void setLabel(String label) {
        comboBox.setLabel(label);
    }

    @Override
    public String getLabel() {
        return comboBox.getLabel();
    }
}