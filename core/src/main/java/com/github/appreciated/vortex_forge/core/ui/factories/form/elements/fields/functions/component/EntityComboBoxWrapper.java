package com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.functions.component;

import com.github.appreciated.vortex_forge.core.config.model.ContainsRouteFilter;
import com.github.appreciated.vortex_forge.core.data_provider.ReferenceDataProvider;
import com.github.appreciated.vortex_forge.core.config.model.RouteFilter;
import java.util.ArrayList;
import com.github.appreciated.vortex_forge.core.config.model.FormRoute;
import com.github.appreciated.vortex_forge.core.config.model.StaticRouteFilter;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.github.appreciated.vortex_forge.core.ui.factories.dialog.EntityDialogPayload;
import com.github.appreciated.vortex_forge.core.ui.factories.dialog.FormDialogPayload;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.functions.ReferenceLabels;
import com.vaadin.flow.component.HasHelper;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import java.util.function.Supplier;
import com.github.appreciated.vortex_forge.core.ui.icons.VortexIcon;
import com.github.appreciated.vortex_forge.core.config.model.DynamicRouteFilter;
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

public class EntityComboBoxWrapper<ModelClass, FieldType, RepositoryType> extends HorizontalLayout implements HasValue<ValueChangeEvent<Object>, Object>, HasLabel, HasHelper {

    private final ComboBox<Object> comboBox;
    private final VortexDataStore<FieldType, ?> dataStore;
    private final VortexDataStoreUtilStrategy dataStoreUtil;
    private final ReferenceFieldValueStrategy valueStrategy;
    private final FieldType searchField;
    private final ReferenceField<ModelClass, FieldType, RepositoryType> reference;
    private final ReflectionService<FieldType> reflectionService;
    private Object currentValue;
    private Object currentEntityValue;
    /** Refers to a record that can't be read, for example because it is in the trash. Saving the form must not remove it. */
    private Object unreadableValue;
    private FieldType matchingField;
    private Supplier<Object> matchingValue = () -> null;
    private Button createButton;
    private Dialog createDialog;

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
        this.reflectionService = reflectionService;
        this.valueStrategy = valueStrategy;
        this.comboBox = new ComboBox<>();

        this.reference = refField;
        offer(List.of());

        comboBox.setItemLabelGenerator(item -> ReferenceLabels.label(item, refField, reflectionService));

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

    private void offer(List<RouteFilter<FieldType>> filters) {
        comboBox.setItems(new ReferenceDataProvider<>(reference, filters));
        if (reference.search() != null) {
            // An own search doesn't say how many records it finds
            comboBox.getLazyDataView().setItemCountUnknown();
        }
    }

    /**
     * Only offers records that have the same value as another input of the form. A selection that doesn't match
     * anymore after the user changed the other input is removed.
     */
    public void dependOn(HasValue<?, ?> other, FieldType matchingField) {
        this.matchingField = matchingField;
        matchingValue = () -> other instanceof EntityComboBoxWrapper<?, ?, ?> reference ? reference.currentValue : other.getValue();
        offer(List.of(new DynamicRouteFilter<>(matchingField, matchingValue::get)));
        other.addValueChangeListener(event -> {
            if (event.isFromClient()) {
                setValue(null);
            }
            comboBox.getDataProvider().refreshAll();
        });
    }

    /** Offers to create a missing record with this form, which selects it afterwards. */
    public void allowCreating(FormRoute<ModelClass, FieldType, RepositoryType> form, VortexContext<ModelClass, FieldType, RepositoryType> context) {
        createButton = new Button(context.iconSet().create(VortexIcon.ADD), event -> openCreateDialog(form, context, ""));
        createButton.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_ICON);
        createButton.addClassName("vortex-reference-create");
        createButton.setVisible(!comboBox.isReadOnly());
        setAlignItems(Alignment.BASELINE);
        getThemeList().add("spacing-xs");
        add(createButton);
        comboBox.addCustomValueSetListener(event -> {
            String text = event.getDetail().strip();
            // The label can contain more than the name, so an existing name also arrives here
            List<Object> known = text.isEmpty() ? List.of() : recordsNamed(text);
            showSelection();
            if (known.size() == 1) {
                comboBox.setValue(known.getFirst());
            } else if (known.isEmpty() && !text.isEmpty()) {
                openCreateDialog(form, context, text);
            }
        });
    }

    private List<Object> recordsNamed(String text) {
        List<RouteFilter<FieldType>> filters = new ArrayList<>();
        if (matchingField != null) {
            filters.add(new DynamicRouteFilter<>(matchingField, matchingValue::get));
        }
        filters.add(new StaticRouteFilter<>(searchField, text));
        // Finds the exact name even among many similar ones. Only the search ignores upper and lower case
        List<Object> exact = new ArrayList<>(dataStore.getRecordsFromTableWhereFiltersEqual(filters, 0, 2));
        if (!exact.isEmpty()) {
            return exact;
        }
        filters.set(filters.size() - 1, new ContainsRouteFilter<>(searchField, text));
        return dataStore.getRecordsFromTableWhereFiltersEqual(filters, 0, 50).stream().map(Object.class::cast)
                .filter(item -> text.equalsIgnoreCase(reflectionService.getString(item, searchField)))
                .toList();
    }

    /** Replaces a text that the user typed with the label of the selected record. */
    private void showSelection() {
        Object selected = comboBox.getValue();
        comboBox.getElement().executeJs("this._inputElementValue = $0", selected == null ? "" : comboBox.getItemLabelGenerator().apply(selected));
    }

    private void openCreateDialog(FormRoute<ModelClass, FieldType, RepositoryType> form, VortexContext<ModelClass, FieldType, RepositoryType> context, String text) {
        // A click on the button also reports the text typed before
        if (createDialog != null && createDialog.isOpened()) {
            return;
        }
        var payload = new NewRecord<ModelClass, FieldType>(FormDialogPayload.<FieldType>builder()
                .matching(text.isEmpty() ? List.of() : List.of(new StaticRouteFilter<>(searchField, text)))
                .field(matchingField, matchingValue.get())
                .build());
        createDialog = form.dialogFactory().create(payload, form, null, form.dataStoreConfig().dataStoreInstance(), context,
                () -> comboBox.setValue(dataStore.getRecordById(reflectionService.getId(payload.record))), () -> {});
        createDialog.open();
    }

    /** Remembers the record of the dialog, which has its ID after it was saved. */
    private static final class NewRecord<ModelClass, FieldType> implements EntityDialogPayload<ModelClass, FieldType> {
        private final EntityDialogPayload<ModelClass, FieldType> values;
        private ModelClass record;

        private NewRecord(FormDialogPayload<FieldType> values) {
            this.values = (EntityDialogPayload<ModelClass, FieldType>) (Object) values;
        }

        @Override
        public void applyBeforeBind(ModelClass entity, VortexDataStore<FieldType, ModelClass> dataStore, VortexContext<ModelClass, FieldType, ?> context) {
            record = entity;
            values.applyBeforeBind(entity, dataStore, context);
        }

        @Override
        public void applyBeforeSave(ModelClass entity, VortexDataStore<FieldType, ModelClass> dataStore, VortexContext<ModelClass, FieldType, ?> context) {
            values.applyBeforeSave(entity, dataStore, context);
        }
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
        if (createButton != null) {
            createButton.setVisible(!readOnly);
        }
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
        if (createButton != null) {
            createButton.setAriaLabel(label + ": " + getTranslation("button.create.title"));
            createButton.setTooltipText(getTranslation("button.create.title"));
        }
    }

    @Override
    public void setHelperText(String helperText) {
        comboBox.setHelperText(helperText);
    }

    @Override
    public String getHelperText() {
        return comboBox.getHelperText();
    }

    @Override
    public void setHelperComponent(Component component) {
        comboBox.setHelperComponent(component);
    }

    @Override
    public Component getHelperComponent() {
        return comboBox.getHelperComponent();
    }

    @Override
    public String getLabel() {
        return comboBox.getLabel();
    }
}