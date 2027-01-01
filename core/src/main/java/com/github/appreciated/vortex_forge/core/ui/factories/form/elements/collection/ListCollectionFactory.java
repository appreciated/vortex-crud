package com.github.appreciated.vortex_forge.core.ui.factories.form.elements.collection;

import java.util.function.Consumer;
import com.github.appreciated.vortex_forge.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_forge.core.config.model.FormRouteProvider;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.functions.ReferenceLabels;
import com.github.appreciated.vortex_forge.core.config.model.*;
import com.github.appreciated.vortex_forge.core.data_provider.GenericFilterableDataProvider;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.github.appreciated.vortex_forge.core.ui.factories.dialog.ConnectDialogPayload;
import com.github.appreciated.vortex_forge.core.ui.factories.dialog.DialogPayload;
import com.github.appreciated.vortex_forge.core.ui.factories.dialog.FormDialogPayload;
import com.github.appreciated.vortex_forge.core.config.model.fields.SelectField;
import com.github.appreciated.vortex_forge.core.ui.components.SelectChip;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.collection.item.DefaultCollectionItem;
import com.github.appreciated.vortex_forge.core.ui.icons.VortexIcon;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dependency.CssImport;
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

@CssImport("./vortex-route-header.css")
public class ListCollectionFactory<ModelClass, FieldType, RepositoryType> implements VortexCollectionFactory<ModelClass, FieldType, RepositoryType> {

    @Override
    public Component createCollection(Object foreignKey,
                                      RouteRenderer<ModelClass, FieldType, RepositoryType> routeRenderer,
                                      Collection<ModelClass, FieldType, RepositoryType> collection,
                                      VortexContext<ModelClass, FieldType, RepositoryType> context) {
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
        if (foreignKey != null && collection.dialogFactory() != null && context.canWrite(routeRenderer) && !context.isReadOnly(routeRenderer, collection)) {
            Button button = new Button(context.iconSet().create(VortexIcon.ADD));
            button.addThemeVariants(LUMO_PRIMARY);
            button.setAriaLabel(items.getTranslation("button.create.title"));
            button.addClickListener(event -> openDialog(null, foreignKey, routeRenderer, collection, context, reload));
            header.add(button);
        }
        VerticalLayout list = new VerticalLayout(header, items, empty);
        list.setPadding(false);
        list.setSpacing(true);
        list.getStyle().setGap("var(--vaadin-padding-s)");
        return list;
    }

    private DataProvider<Object, ?> records(Object foreignKey, Collection<ModelClass, FieldType, RepositoryType> collection, VortexContext<ModelClass, FieldType, RepositoryType> context,
                                            Consumer<List<Object>> onPage) {
        VortexDataStore<FieldType, ModelClass> dataStore = collection.dataStoreInstance();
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
                                 VortexContext<ModelClass, FieldType, RepositoryType> context,
                                 ReferenceLabels<FieldType> labels,
                                 Runnable reload) {
        ReflectionService<FieldType> reflectionService = context.reflectionService();
        boolean canWrite = context.canWrite(parentRoute) && !context.isReadOnly(parentRoute, collection);
        boolean isOneToMany = collection.oneToMany() != null;

        DefaultCollectionItem item = new DefaultCollectionItem();
        if (collection.dialogFactory() != null && (canWrite || isOneToMany)) {
            Object entityId = isOneToMany ? reflectionService.getId(record) : foreignKey;
            item.getContent().addClickListener(event -> openDialog(entityId, foreignKey, parentRoute, collection, context, reload));
        }
        renderItemFields(item, record, collection, context, labels);

        if (canWrite && (!isOneToMany || canDelete(collection.form(), (ModelClass) record))) {
            Button remove = new Button(context.iconSet().create(VortexIcon.CANCEL));
            remove.addThemeVariants(LUMO_TERTIARY_INLINE, LUMO_SMALL, LUMO_ICON);
            remove.getStyle().set("color", "var(--vaadin-text-color-secondary, var(--lumo-secondary-text-color))");
            remove.setAriaLabel(item.getTranslation("button.delete.title"));
            remove.addClickListener(event -> {
                try {
                    if (isOneToMany) {
                        collection.dataStoreInstance().deleteRecordById(context.dataStoreUtil().getId(record));
                    } else {
                        // Others may be connected to the record as well, so only the connection goes away
                        context.manyToManyPersistenceStrategy().deleteAll(foreignKey, List.of(record), collection.manyToMany());
                    }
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
        spaced.getStyle().setPaddingBottom("var(--vaadin-padding-xs, 4px)");
        return spaced;
    }

    private void renderItemFields(DefaultCollectionItem item,
                                  Object record,
                                  Collection<ModelClass, FieldType, RepositoryType> collection,
                                  VortexContext<ModelClass, FieldType, RepositoryType> context,
                                  ReferenceLabels<FieldType> labels) {
        List<FieldType> fields = shownFields(collection);
        if (fields.isEmpty()) {
            return;
        }
        if (fields.size() == 1) {
            FieldType only = fields.getFirst();
            Span text = new Span(formatFieldValue(item, record, only, collection, context, labels));
            text.addClassName("vortex-collection-primary");
            item.addContent(text);
            return;
        }
        FieldType titleField = collection.form() != null ? collection.form().titleField() : null;
        FieldType primary = (titleField != null && fields.contains(titleField)) ? titleField : fields.getFirst();

        Div row = new Div();
        row.setWidthFull();
        row.getStyle()
                .set("display", "flex")
                .set("align-items", "center")
                .set("justify-content", "space-between")
                .set("flex-wrap", "wrap")
                .set("gap", "var(--vaadin-gap-xs, 4px) var(--vaadin-gap-m, 16px)");

        String primaryText = formatFieldValue(item, record, primary, collection, context, labels);
        if (!primaryText.isBlank()) {
            Span primarySpan = new Span(primaryText);
            primarySpan.addClassName("vortex-collection-primary");
            row.add(primarySpan);
        }

        Div meta = new Div();
        meta.addClassName("vortex-collection-meta");
        meta.getStyle().set("margin-top", "0");
        for (FieldType field : fields) {
            if (Objects.equals(field, primary)) {
                continue;
            }
            Field<ModelClass, FieldType, RepositoryType> fieldConfig = collection.dataStoreConfig().fields().get(field);
            if (fieldConfig instanceof SelectField<?, ?, ?> selectField) {
                Object raw = context.reflectionService().getValue(record, field);
                if (raw == null) {
                    continue;
                }
                Selects selects = context.configService() != null && context.configService().configuration() != null
                        ? context.configService().configuration().selects()
                        : null;
                Div pair = new Div();
                pair.addClassName("vortex-collection-field");
                String fieldLabel = findFieldLabel(item, collection, field);
                if (fieldLabel != null && !fieldLabel.isBlank()) {
                    Span labelSpan = new Span(fieldLabel + ":");
                    labelSpan.addClassName("vortex-collection-field-label");
                    pair.add(labelSpan);
                }
                pair.add(SelectChip.create(item, raw, selectField, selects));
                meta.add(pair);
                continue;
            }
            String value = formatFieldValue(item, record, field, collection, context, labels);
            if (value.isBlank()) {
                continue;
            }
            Div pair = new Div();
            pair.addClassName("vortex-collection-field");
            String fieldLabel = findFieldLabel(item, collection, field);
            if (fieldLabel != null && !fieldLabel.isBlank()) {
                Span labelSpan = new Span(fieldLabel + ":");
                labelSpan.addClassName("vortex-collection-field-label");
                pair.add(labelSpan);
            }
            Span valueSpan = new Span(value);
            valueSpan.addClassName("vortex-collection-field-value");
            pair.add(valueSpan);
            meta.add(pair);
        }
        if (meta.getComponentCount() > 0) {
            row.add(meta);
        }
        item.addContent(row);
    }

    private String formatFieldValue(Component owner,
                                    Object record,
                                    FieldType field,
                                    Collection<ModelClass, FieldType, RepositoryType> collection,
                                    VortexContext<ModelClass, FieldType, RepositoryType> context,
                                    ReferenceLabels<FieldType> labels) {
        Field<ModelClass, FieldType, RepositoryType> fieldConfig = collection.dataStoreConfig().fields().get(field);
        if (fieldConfig instanceof SelectField<?, ?, ?> selectField) {
            Selects selects = context.configService() != null && context.configService().configuration() != null
                    ? context.configService().configuration().selects()
                    : null;
            return SelectChip.label(owner, context.reflectionService().getValue(record, field), selectField, selects);
        }
        Object raw = labels.of(record, field, fieldConfig);
        return Objects.toString(com.github.appreciated.vortex_forge.core.ui.factories.route.list.DefaultListColumnImplCallback
                .formatValue(raw, fieldConfig), "");
    }

    private String findFieldLabel(Component owner,
                                  Collection<ModelClass, FieldType, RepositoryType> collection,
                                  FieldType field) {
        if (collection.form() == null || collection.form().fields() == null) {
            return null;
        }
        for (InternalFormElement<FieldType> element : collection.form().fields()) {
            if (Objects.equals(element.field(), field) && element.label() != null) {
                return owner.getTranslation(element.label());
            }
        }
        return null;
    }

    private boolean canDelete(FormRouteProvider<ModelClass, FieldType, RepositoryType> form, ModelClass record) {
        return form == null || !form.isDeleteButtonHidden() && !form.forRecord(record).readOnly();
    }

    private void openDialog(Object entityId,
                            Object foreignKey,
                            RouteRenderer<ModelClass, FieldType, RepositoryType> parentRoute,
                            Collection<ModelClass, FieldType, RepositoryType> collection,
                            VortexContext<ModelClass, FieldType, RepositoryType> context,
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
