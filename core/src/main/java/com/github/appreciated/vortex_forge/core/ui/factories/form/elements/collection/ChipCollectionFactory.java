package com.github.appreciated.vortex_forge.core.ui.factories.form.elements.collection;

import com.github.appreciated.vortex_forge.core.config.model.Collection;
import com.github.appreciated.vortex_forge.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_forge.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_forge.core.entity.data_store.ManyToManyPersistenceStrategy;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.combobox.MultiSelectComboBox;
import com.vaadin.flow.component.combobox.MultiSelectComboBox.AutoExpandMode;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.data.provider.CallbackDataProvider;
import com.vaadin.flow.data.renderer.ComponentRenderer;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Renders a many-to-many {@link Collection} (such as labels or tags) using Vaadin's native
 * {@link MultiSelectComboBox} with searchable dropdown items, optional color swatches,
 * and immediate join-table persistence.
 */
public class ChipCollectionFactory<ModelClass, FieldType, RepositoryType>
        implements VortexCollectionFactory<ModelClass, FieldType, RepositoryType> {

    private static final Pattern HEX_COLOR = Pattern.compile("^#[0-9A-Fa-f]{3}([0-9A-Fa-f]{3})?$");

    private final FieldType labelField;
    private final FieldType colorField;

    public ChipCollectionFactory(FieldType labelField, FieldType colorField) {
        this.labelField = Objects.requireNonNull(labelField, "labelField");
        this.colorField = colorField;
    }

    @Override
    public Component createCollection(Object foreignKey,
                                      RouteRenderer<ModelClass, FieldType, RepositoryType> routeRenderer,
                                      Collection<ModelClass, FieldType, RepositoryType> collection,
                                      VortexContext<ModelClass, FieldType, RepositoryType> context) {
        if (collection.manyToMany() == null) {
            throw new IllegalArgumentException("ChipCollectionFactory requires a manyToMany collection");
        }
        VortexDataStore<FieldType, ModelClass> dataStore = collection.dataStoreInstance();
        ManyToManyPersistenceStrategy<ModelClass, FieldType, RepositoryType> strategy = context.manyToManyPersistenceStrategy();
        ReflectionService<FieldType> reflection = context.reflectionService();
        boolean canWrite = context.canWrite(routeRenderer) && !context.isReadOnly(routeRenderer, collection);

        MultiSelectComboBox<ModelClass> comboBox = new MultiSelectComboBox<>();
        comboBox.setLabel(comboBox.getTranslation(collection.label()));
        comboBox.setWidthFull();
        comboBox.setAutoExpand(AutoExpandMode.BOTH);
        comboBox.setReadOnly(!canWrite);
        comboBox.setClearButtonVisible(canWrite);
        comboBox.setItemLabelGenerator(item -> Objects.toString(reflection.getString(item, labelField), ""));

        if (colorField != null) {
            comboBox.setRenderer(new ComponentRenderer<>(item -> renderDropdownItem(item, reflection)));
        }

        CallbackDataProvider<ModelClass, String> dataProvider = new CallbackDataProvider<>(
                query -> {
                    String filter = query.getFilter().orElse("");
                    List<ModelClass> items = filter.isBlank()
                            ? dataStore.getRecordsFromTable(query.getOffset(), query.getLimit())
                            : dataStore.getRecordsFromTableWhereColumnLike(labelField, filter, query.getOffset(), query.getLimit());
                    return items.stream();
                },
                query -> {
                    String filter = query.getFilter().orElse("");
                    return filter.isBlank()
                            ? dataStore.count()
                            : dataStore.countWhereColumnLike(labelField, filter);
                },
                strategy::getObjectId
        );
        comboBox.setItems(dataProvider);

        Map<String, ModelClass> attachedById = new LinkedHashMap<>();
        Runnable reload = () -> {
            attachedById.clear();
            Set<ModelClass> current = new LinkedHashSet<>();
            if (foreignKey != null) {
                for (ModelClass item : strategy.resolveManyToMany(dataStore, collection.manyToMany(), foreignKey)) {
                    attachedById.put(strategy.getObjectId(item), item);
                    current.add(item);
                }
            }
            comboBox.setValue(current);
        };
        reload.run();

        if (canWrite && foreignKey == null) {
            ConnectionsOfNewRecord.connectOnSave(comboBox, id -> {
                if (!comboBox.isEmpty()) {
                    strategy.insert(id, List.copyOf(comboBox.getValue()), collection.manyToMany());
                }
            });
        } else if (canWrite) {
            comboBox.addValueChangeListener(event -> {
                if (!event.isFromClient()) {
                    return;
                }
                Map<String, ModelClass> selectedById = new LinkedHashMap<>();
                for (ModelClass item : event.getValue()) {
                    selectedById.put(strategy.getObjectId(item), item);
                }
                List<Object> toInsert = new ArrayList<>();
                for (Map.Entry<String, ModelClass> entry : selectedById.entrySet()) {
                    if (!attachedById.containsKey(entry.getKey())) {
                        toInsert.add(entry.getValue());
                    }
                }
                List<Object> toDelete = new ArrayList<>();
                for (Map.Entry<String, ModelClass> entry : attachedById.entrySet()) {
                    if (!selectedById.containsKey(entry.getKey())) {
                        toDelete.add(entry.getValue());
                    }
                }
                try {
                    if (!toInsert.isEmpty()) {
                        strategy.insert(foreignKey, toInsert, collection.manyToMany());
                    }
                    if (!toDelete.isEmpty()) {
                        strategy.deleteAll(foreignKey, toDelete, collection.manyToMany());
                    }
                    attachedById.clear();
                    attachedById.putAll(selectedById);
                } catch (HookValidationException rejected) {
                    rejected.show(comboBox);
                    reload.run();
                }
            });
        }

        return comboBox;
    }

    private Component renderDropdownItem(ModelClass item, ReflectionService<FieldType> reflection) {
        String text = Objects.toString(reflection.getString(item, labelField), "");
        String rawColor = colorField != null ? reflection.getString(item, colorField) : null;
        String hex = rawColor != null && HEX_COLOR.matcher(rawColor.trim()).matches() ? rawColor.trim() : null;

        HorizontalLayout row = new HorizontalLayout();
        row.setAlignItems(FlexComponent.Alignment.CENTER);
        row.setPadding(false);
        row.setSpacing(false);
        row.getStyle().set("gap", "8px");
        if (hex != null) {
            Span dot = new Span();
            dot.getStyle()
                    .set("width", "10px")
                    .set("height", "10px")
                    .set("border-radius", "999px")
                    .set("background", hex)
                    .set("flex-shrink", "0");
            row.add(dot);
        }
        row.add(new Span(text));
        return row;
    }
}
