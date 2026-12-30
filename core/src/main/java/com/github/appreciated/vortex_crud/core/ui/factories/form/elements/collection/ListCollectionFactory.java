package com.github.appreciated.vortex_crud.core.ui.factories.form.elements.collection;

import java.util.function.Consumer;
import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_crud.core.config.model.FormRouteProvider;
import com.github.appreciated.vortex_crud.core.ui.factories.form.elements.fields.functions.ReferenceLabels;
import com.github.appreciated.vortex_crud.core.config.model.*;
import com.github.appreciated.vortex_crud.core.data_provider.GenericFilterableDataProvider;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.core.ui.factories.dialog.ConnectDialogPayload;
import com.github.appreciated.vortex_crud.core.ui.factories.dialog.DialogPayload;
import com.github.appreciated.vortex_crud.core.ui.factories.dialog.FormDialogPayload;
import com.github.appreciated.vortex_crud.core.ui.factories.form.elements.collection.item.DefaultCollectionItem;
import com.github.appreciated.vortex_crud.core.ui.icons.VortexCrudIcon;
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

import java.util.List;
import java.util.Objects;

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

        var labels = new ReferenceLabels<>(context.reflectionService(), context.referenceFieldValueStrategy(), context.dataStoreUtil());
        Runnable reload = () -> {
            DataProvider<Object, ?> records = records(foreignKey, collection, context, page -> shownFields(collection)
                    .forEach(field -> labels.load(page, field, collection.dataStoreConfig().fields().get(field))));
            boolean isEmpty = records.size(new Query<>()) == 0;
            items.setDataProvider(records);
            items.setVisible(!isEmpty);
            empty.setVisible(isEmpty);
        };
        items.setRenderer(new ComponentRenderer<>(record -> createItem(record, foreignKey, routeRenderer, collection, context, labels, reload)));
        reload.run();

        HorizontalLayout header = new HorizontalLayout();
        header.setAlignItems(FlexComponent.Alignment.CENTER);
        header.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);
        header.setWidthFull();
        header.add(new H4(items.getTranslation(collection.label())));
        // A new record has no id yet that its items could refer to
        if (foreignKey != null && context.canWrite(routeRenderer) && !context.isReadOnly(routeRenderer, collection)) {
            Button button = new Button(context.iconSet().create(VortexCrudIcon.ADD));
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

    private DataProvider<Object, ?> records(Object foreignKey, Collection<ModelClass, FieldType, RepositoryType> collection, VortexCrudContext<ModelClass, FieldType, RepositoryType> context,
                                            Consumer<List<Object>> onPage) {
        VortexCrudDataStore<FieldType, ModelClass> dataStore = collection.dataStoreInstance();
        if (foreignKey == null) {
            return new ListDataProvider<>(List.of());
        }
        if (collection.oneToMany() == null) {
            List<Object> records = List.copyOf((java.util.Collection<Object>) context.manyToManyPersistenceStrategy()
                    .resolveManyToMany(dataStore, collection.manyToMany(), foreignKey));
            onPage.accept(records);
            return new ListDataProvider<>(records);
        }
        FieldType referenceField = collection.oneToMany().getReferenceField(collection);
        return new GenericFilterableDataProvider<>(dataStore, null, List.of(new StaticRouteFilter<>(referenceField, foreignKey))).onPage(onPage);
    }

    private List<FieldType> shownFields(Collection<ModelClass, FieldType, RepositoryType> collection) {
        return collection.children() != null && !collection.children().isEmpty() ? collection.children()
                : collection.form().fields().stream().map(InternalFormElement::field).toList();
    }

    private Component createItem(Object record,
                                 Object foreignKey,
                                 RouteRenderer<ModelClass, FieldType, RepositoryType> parentRoute,
                                 Collection<ModelClass, FieldType, RepositoryType> collection,
                                 VortexCrudContext<ModelClass, FieldType, RepositoryType> context,
                                 ReferenceLabels<FieldType> labels,
                                 Runnable reload) {
        ReflectionService<FieldType> reflectionService = context.reflectionService();
        boolean canWrite = context.canWrite(parentRoute) && !context.isReadOnly(parentRoute, collection);
        boolean isOneToMany = collection.oneToMany() != null;

        DefaultCollectionItem item = new DefaultCollectionItem();
        if (canWrite || isOneToMany) {
            Object entityId = isOneToMany ? reflectionService.getId(record) : foreignKey;
            item.getContent().addClickListener(event -> openDialog(entityId, foreignKey, parentRoute, collection, context, reload));
        }
        shownFields(collection).forEach(field -> item.addContent(new Span(Objects.toString(labels.of(record, field, collection.dataStoreConfig().fields().get(field)), ""))));

        if (canWrite && canDelete(collection.form(), (ModelClass) record)) {
            Button remove = new Button(context.iconSet().create(VortexCrudIcon.DELETE));
            remove.addThemeVariants(LUMO_TERTIARY, LUMO_SMALL, LUMO_ERROR);
            remove.addClickListener(event -> {
                try {
                    collection.dataStoreInstance().deleteRecordById(context.dataStoreUtil().getId(record));
                    reload.run();
                } catch (HookValidationException rejected) {
                    rejected.show(remove);
                }
            });
            item.addActions(remove);
        }
        // The list doesn't take margins into account
        Div spaced = new Div(item);
        spaced.setWidthFull();
        spaced.getStyle().setPaddingBottom("var(--vaadin-padding-s)");
        return spaced;
    }

    private boolean canDelete(FormRouteProvider<ModelClass, FieldType, RepositoryType> form, ModelClass record) {
        return form == null || !form.isDeleteButtonHidden() && !form.forRecord(record).readOnly();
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
                collection.form() != null ? collection.form().inheritRoles(
                        context.isReadOnly(parentRoute, collection) ? new ReadOnly(parentRoute.writeRoles(), parentRoute.readOnlyRoles()) : parentRoute) : null,
                collection,
                collection.dataStoreInstance(),
                context,
                reload::run,
                () -> {
                }).open();
    }

    private record ReadOnly(List<String> writeRoles, List<String> readOnlyRoles) implements AccessControlled {

        @Override
        public boolean readOnly() {
            return true;
        }
    }
}
