package com.github.appreciated.vortex_crud.core.ui.factories.form.elements.collection;

import com.github.appreciated.vortex_crud.core.config.model.*;
import com.github.appreciated.vortex_crud.core.entity.VortexCrudDataStoreUtilStrategy;
import com.github.appreciated.vortex_crud.core.entity.data_store.ManyToManyPersistenceStrategy;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.core.ui.factories.form.elements.collection.item.DefaultCollectionItem;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.Text;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.H4;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;

import java.util.List;

import static com.vaadin.flow.component.button.ButtonVariant.*;

public class ListCollectionFactory<ModelClass, FieldType, RepositoryType> implements VortexCrudCollectionFactory<ModelClass, FieldType, RepositoryType> {

    @Override
    public Component createCollection(Object foreignKey,
                                      RouteRenderer<ModelClass, FieldType, RepositoryType> routeRenderer,
                                      Collection<ModelClass, FieldType, RepositoryType> factoryConfig,
                                      VortexCrudContext<ModelClass, FieldType, RepositoryType> context) {

        VerticalLayout list = new VerticalLayout();
        list.setPadding(false);
        list.setSpacing(true);
        list.getStyle().setMarginTop("calc(var(--lumo-font-size-s) * 1.5)").setGap("var(--vaadin-padding-s)");
        HorizontalLayout header = new HorizontalLayout();
        header.setAlignItems(FlexComponent.Alignment.CENTER);
        header.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);
        header.setWidthFull();
        header.add(new H4(list.getTranslation(factoryConfig.label())));
        if (context.canWrite(routeRenderer)) {
            Button button = new Button(VaadinIcon.PLUS.create());
            button.addThemeVariants(LUMO_PRIMARY);
            button.addClickListener(event -> openDialog(null, foreignKey, routeRenderer, factoryConfig, list, header, context));
            header.add(button);
        }
        loadCollection(foreignKey, routeRenderer, factoryConfig, list, header, context);
        return list;
    }

    private void loadCollection(Object foreignKeyValue,
                                    RouteRenderer<ModelClass, FieldType, RepositoryType> parentRoute,
                                Collection<ModelClass, FieldType, RepositoryType> data,
                                VerticalLayout list,
                                HorizontalLayout header,
                                VortexCrudContext<ModelClass, FieldType, RepositoryType> context) {
        ManyToManyPersistenceStrategy<ModelClass, FieldType, RepositoryType> manyToManyPersistenceStrategy = context.manyToManyPersistenceStrategy();

        list.removeAll();
        list.add(header);

        VortexCrudDataStore<FieldType, ModelClass> dataStore = data.dataStoreInstance();

        java.util.Collection<Object> records = (data.manyToMany() != null) ?
                (java.util.Collection<Object>) manyToManyPersistenceStrategy.resolveManyToMany(dataStore, data.manyToMany(), foreignKeyValue) :
                (java.util.Collection<Object>) data.oneToMany().getData(foreignKeyValue, dataStore, data);

        if (data.oneToMany() != null) {
            addOneToManyItems(foreignKeyValue, parentRoute, data, list, header, records, dataStore, context);
        } else if (data.manyToMany() != null) {
            addManyToManyItems(foreignKeyValue, parentRoute, data, list, header, records, dataStore, context);
        } else {
            throw new IllegalArgumentException("No collection found for " + foreignKeyValue);
        }
        if (records.isEmpty()) {
            list.add(new Text(list.getTranslation(data.emptyMessage())));
        }
    }

    private void addManyToManyItems(Object foreignKeyValue,
                                    RouteRenderer<ModelClass, FieldType, RepositoryType> parentRoute,
                                    Collection<ModelClass, FieldType, RepositoryType> internalFormElement,
                                    VerticalLayout list,
                                    HorizontalLayout header,
                                    java.util.Collection<Object> records,
                                    VortexCrudDataStore<FieldType, ?> dataStore,
                                    VortexCrudContext<ModelClass, FieldType, RepositoryType> context) {
        ReflectionService<FieldType> reflectionService = context.reflectionService();
        VortexCrudDataStoreUtilStrategy dataStoreUtil = context.dataStoreUtil();

        boolean canWrite = context.canWrite(parentRoute);
        for (Object record : records) {
            DefaultCollectionItem item = new DefaultCollectionItem();
            if (canWrite) {
                item.getContent().addClickListener(event -> openDialog(foreignKeyValue, foreignKeyValue, parentRoute, internalFormElement, list, header, context));
            }
            List<FieldType> children = internalFormElement.children();
            children.forEach(fieldId -> item.addContent(new Text(reflectionService.getString(record, fieldId))));
            if (canWrite) {
                Button remove = new Button(VaadinIcon.TRASH.create());
                remove.addThemeVariants(LUMO_TERTIARY, LUMO_SMALL, LUMO_ERROR);
                remove.addClickListener(event -> {
                    dataStore.deleteRecordById(dataStoreUtil.getId(record));
                    loadCollection(foreignKeyValue, parentRoute, internalFormElement, list, header, context);
                });
                item.addActions(remove);
            }
            list.add(item);
        }
    }

    private void addOneToManyItems(Object foreignKeyValue,
                                    RouteRenderer<ModelClass, FieldType, RepositoryType> parentRoute,
                                   Collection<ModelClass, FieldType, RepositoryType> internalFormElement,
                                   VerticalLayout list,
                                   HorizontalLayout header,
                                   java.util.Collection<Object> records,
                                   VortexCrudDataStore<FieldType, ?> dataStore,
                                   VortexCrudContext<ModelClass, FieldType, RepositoryType> context) {
        ReflectionService<FieldType> reflectionService = context.reflectionService();
        VortexCrudDataStoreUtilStrategy dataStoreUtil = context.dataStoreUtil();

        boolean canWrite = context.canWrite(parentRoute);
        for (Object record : records) {
            DefaultCollectionItem item = new DefaultCollectionItem();
            item.getContent().addClickListener(event -> openDialog(reflectionService.getId(record), foreignKeyValue, parentRoute, internalFormElement, list, header, context));

            List<FieldType> children = internalFormElement.children();
            if (children != null && !children.isEmpty()) {
                children.forEach(fieldId -> item.addContent(new Text(reflectionService.getString(record, fieldId))));
            } else {
                FormRouteProvider<ModelClass, FieldType, RepositoryType> childRoute = internalFormElement.form();
                for (InternalFormElement<FieldType> child : childRoute.fields()) {
                    String textValue = reflectionService.getString(record, child.field());
                    item.addContent(new Text(textValue));
                }
            }

            if (canWrite) {
                Button remove = new Button(VaadinIcon.TRASH.create());
                remove.addThemeVariants(LUMO_TERTIARY, LUMO_SMALL, LUMO_ERROR);
                remove.addClickListener(event -> {
                    dataStore.deleteRecordById(dataStoreUtil.getId(record));
                    loadCollection(foreignKeyValue, parentRoute, internalFormElement, list, header, context);
                });
                item.addActions(remove);
            }
            list.add(item);
        }
    }

    private void openDialog(Object entityId,
                            Object foreignKeyValue,
                            RouteRenderer<ModelClass, FieldType, RepositoryType> parentRoute,
                            Collection<ModelClass, FieldType, RepositoryType> internalFormElement,
                            VerticalLayout list,
                            HorizontalLayout header,
                            VortexCrudContext<ModelClass, FieldType, RepositoryType> context) {
        Collection<ModelClass, FieldType, RepositoryType> collectionData = internalFormElement;
        CollectionConfiguration<ModelClass, FieldType, RepositoryType> data = collectionData;
        FieldType referenceField = (data.manyToMany() != null) ?
                data.manyToMany().associativeSourceIdField() :
                data.oneToMany().getReferenceField(data);

        com.github.appreciated.vortex_crud.core.ui.factories.dialog.DialogPayload payload = (data.manyToMany() != null)
                ? new com.github.appreciated.vortex_crud.core.ui.factories.dialog.ConnectDialogPayload<>(entityId, foreignKeyValue, referenceField)
                : com.github.appreciated.vortex_crud.core.ui.factories.dialog.FormDialogPayload.<FieldType>builder()
                        .entityId(entityId)
                        .field(referenceField, foreignKeyValue)
                        .build();

        com.vaadin.flow.component.dialog.Dialog dialog = collectionData.dialogFactory().create(
                payload,
                collectionData.form() != null ? collectionData.form().inheritRoles(parentRoute) : null,
                collectionData,
                collectionData.dataStoreInstance(),
                context,
                () -> loadCollection(foreignKeyValue, parentRoute, internalFormElement, list, header, context),
                () -> {
                });
        dialog.open();
    }
}
