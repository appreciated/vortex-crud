package com.github.appreciated.vortex_crud.core.ui.factories.form.elements.collection;

import com.github.appreciated.vortex_crud.core.config.model.*;
import com.github.appreciated.vortex_crud.core.config.model.fields.ReferenceField;
import com.github.appreciated.vortex_crud.core.data_provider.GenericFilterableDataProvider;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.core.ui.factories.dialog.ConnectDialogPayload;
import com.github.appreciated.vortex_crud.core.ui.factories.dialog.DialogPayload;
import com.github.appreciated.vortex_crud.core.ui.factories.dialog.FormDialogPayload;
import com.github.appreciated.vortex_crud.core.ui.factories.form.elements.collection.item.DefaultCollectionItem;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H4;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.virtuallist.VirtualList;
import com.vaadin.flow.data.provider.DataProvider;
import com.vaadin.flow.data.provider.ListDataProvider;
import com.vaadin.flow.data.provider.Query;
import com.vaadin.flow.data.renderer.ComponentRenderer;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static com.vaadin.flow.component.button.ButtonVariant.*;

public class ListCollectionFactory<ModelClass, FieldType, RepositoryType> implements VortexCrudCollectionFactory<ModelClass, FieldType, RepositoryType> {

    @Override
    public Component createCollection(Object foreignKey,
                                      RouteRenderer<ModelClass, FieldType, RepositoryType> routeRenderer,
                                      Collection<ModelClass, FieldType, RepositoryType> collection,
                                      VortexCrudContext<ModelClass, FieldType, RepositoryType> context) {
        if (collection.oneToMany() == null && collection.manyToMany() == null) {
            throw new IllegalArgumentException("No collection found for " + foreignKey);
        }
        VirtualList<Object> items = new VirtualList<>();
        items.setWidthFull();
        // As high as its items up to the maximum. Without a minimum the list would never start to render
        items.getStyle().setHeight("auto").setMinHeight("1px").setMaxHeight("400px");
        Span empty = new Span(items.getTranslation(collection.emptyMessage()));

        Runnable reload = () -> {
            DataProvider<Object, ?> records = records(foreignKey, collection, context);
            boolean isEmpty = records.size(new Query<>()) == 0;
            items.setDataProvider(records);
            items.setVisible(!isEmpty);
            empty.setVisible(isEmpty);
        };
        // Many items refer to the same few records, so read each of them once
        Map<Object, String> referenceLabels = new HashMap<>();
        items.setRenderer(new ComponentRenderer<>(record -> createItem(record, foreignKey, routeRenderer, collection, context, referenceLabels, reload)));
        reload.run();

        HorizontalLayout header = new HorizontalLayout();
        header.setAlignItems(FlexComponent.Alignment.CENTER);
        header.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);
        header.setWidthFull();
        header.add(new H4(items.getTranslation(collection.label())));
        if (context.canWrite(routeRenderer)) {
            Button button = new Button(VaadinIcon.PLUS.create());
            button.addThemeVariants(LUMO_PRIMARY);
            button.addClickListener(event -> openDialog(null, foreignKey, routeRenderer, collection, context, reload));
            header.add(button);
        }
        VerticalLayout list = new VerticalLayout(header, items, empty);
        list.setPadding(false);
        list.setSpacing(true);
        list.getStyle().setMarginTop("calc(var(--lumo-font-size-s) * 1.5)").setGap("var(--vaadin-padding-s)");
        return list;
    }

    private DataProvider<Object, ?> records(Object foreignKey, Collection<ModelClass, FieldType, RepositoryType> collection, VortexCrudContext<ModelClass, FieldType, RepositoryType> context) {
        VortexCrudDataStore<FieldType, ModelClass> dataStore = collection.dataStoreInstance();
        if (foreignKey == null) {
            return new ListDataProvider<>(List.of());
        }
        if (collection.oneToMany() == null) {
            return new ListDataProvider<>((java.util.Collection<Object>) context.manyToManyPersistenceStrategy()
                    .resolveManyToMany(dataStore, collection.manyToMany(), foreignKey));
        }
        FieldType referenceField = collection.oneToMany().getReferenceField(collection);
        return new GenericFilterableDataProvider<>(dataStore, null, List.of(new StaticRouteFilter<>(referenceField, foreignKey)));
    }

    private Component createItem(Object record,
                                 Object foreignKey,
                                 RouteRenderer<ModelClass, FieldType, RepositoryType> parentRoute,
                                 Collection<ModelClass, FieldType, RepositoryType> collection,
                                 VortexCrudContext<ModelClass, FieldType, RepositoryType> context,
                                 Map<Object, String> referenceLabels,
                                 Runnable reload) {
        ReflectionService<FieldType> reflectionService = context.reflectionService();
        boolean canWrite = context.canWrite(parentRoute);
        boolean isOneToMany = collection.oneToMany() != null;

        DefaultCollectionItem item = new DefaultCollectionItem();
        if (canWrite || isOneToMany) {
            Object entityId = isOneToMany ? reflectionService.getId(record) : foreignKey;
            item.getContent().addClickListener(event -> openDialog(entityId, foreignKey, parentRoute, collection, context, reload));
        }
        List<FieldType> fields = collection.children() != null && !collection.children().isEmpty() ? collection.children()
                : collection.form().fields().stream().map(InternalFormElement::field).toList();
        fields.forEach(field -> item.addContent(new Span(text(record, field, collection, context, referenceLabels))));

        if (canWrite) {
            Button remove = new Button(VaadinIcon.TRASH.create());
            remove.addThemeVariants(LUMO_TERTIARY, LUMO_SMALL, LUMO_ERROR);
            remove.addClickListener(event -> {
                collection.dataStoreInstance().deleteRecordById(context.dataStoreUtil().getId(record));
                reload.run();
            });
            item.addActions(remove);
        }
        // The list doesn't take margins into account
        Div spaced = new Div(item);
        spaced.setWidthFull();
        spaced.getStyle().setPaddingBottom("var(--vaadin-padding-s)");
        return spaced;
    }

    private String text(Object record, FieldType field, Collection<ModelClass, FieldType, RepositoryType> collection,
                        VortexCrudContext<ModelClass, FieldType, RepositoryType> context, Map<Object, String> referenceLabels) {
        ReflectionService<FieldType> reflectionService = context.reflectionService();
        Object value = reflectionService.getValue(record, field);
        if (value == null || !(collection.dataStoreConfig().fields().get(field) instanceof ReferenceField<ModelClass, FieldType, RepositoryType> reference)) {
            return reflectionService.getString(record, field);
        }
        return referenceLabels.computeIfAbsent(List.of(field, value), key -> {
            Object referenced = context.referenceFieldValueStrategy().processIncomingValue(value, reference.dataStore(), context.dataStoreUtil()).getEntityValue();
            return referenced == null ? "" : reference.children().stream()
                    .map(child -> reflectionService.getString(referenced, child)).collect(Collectors.joining(", "));
        });
    }

    private void openDialog(Object entityId,
                            Object foreignKey,
                            RouteRenderer<ModelClass, FieldType, RepositoryType> parentRoute,
                            Collection<ModelClass, FieldType, RepositoryType> collection,
                            VortexCrudContext<ModelClass, FieldType, RepositoryType> context,
                            Runnable reload) {
        DialogPayload payload = collection.manyToMany() != null
                ? new ConnectDialogPayload<>(entityId, foreignKey, collection.manyToMany().associativeSourceIdField())
                : FormDialogPayload.<FieldType>builder()
                        .entityId(entityId)
                        .field(collection.oneToMany().getReferenceField(collection), foreignKey)
                        .build();

        collection.dialogFactory().create(
                payload,
                collection.form() != null ? collection.form().inheritRoles(parentRoute) : null,
                collection,
                collection.dataStoreInstance(),
                context,
                reload::run,
                () -> {
                }).open();
    }
}
