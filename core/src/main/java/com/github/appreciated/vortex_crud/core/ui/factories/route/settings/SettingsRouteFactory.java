package com.github.appreciated.vortex_crud.core.ui.factories.route.settings;

import com.github.appreciated.vortex_crud.core.config.model.fields.SwitchField;
import com.github.appreciated.vortex_crud.core.config.model.fields.CheckboxField;
import com.github.appreciated.vortex_crud.core.config.DetailRouteSetting;
import com.github.appreciated.vortex_crud.core.config.VortexCrudPathToRouteResolver;
import com.github.appreciated.vortex_crud.core.config.model.DataStoreConfig;
import com.github.appreciated.vortex_crud.core.config.model.Field;
import com.github.appreciated.vortex_crud.core.config.model.SettingsRoute;
import com.github.appreciated.vortex_crud.core.config.model.SettingsRoute.SettingsItem;
import com.github.appreciated.vortex_crud.core.config.model.SettingsRoute.SettingsSection;
import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.core.ui.components.AccessibleClick;
import com.github.appreciated.vortex_crud.core.ui.components.RouteHeader;
import com.github.appreciated.vortex_crud.core.ui.icons.VortexCrudIcon;
import com.github.appreciated.vortex_crud.core.ui.factories.route.VortexCrudRouteFactory;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HasEnabled;
import com.vaadin.flow.component.HasValue;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.data.binder.Binder;
import com.vaadin.flow.data.binder.ValidationException;
import jakarta.annotation.Nullable;

import java.util.List;

/**
 * Renders a {@link SettingsRoute} as categorized Android Preference-style rows with inline controls
 * or nested sub-screen navigation.
 */
public class SettingsRouteFactory<ModelClass, FieldType, RepositoryType>
        implements VortexCrudRouteFactory<ModelClass, FieldType, RepositoryType> {

    @Override
    @SuppressWarnings("unchecked")
    public Component renderRoute(VortexCrudContext<ModelClass, FieldType, RepositoryType> context,
                                 Integer currentPathIndex,
                                 VortexCrudPathToRouteResolver routeResolver,
                                 @Nullable DetailRouteSetting detailRouteSetting) {
        SettingsRoute<ModelClass, FieldType, RepositoryType> route =
                (SettingsRoute<ModelClass, FieldType, RepositoryType>) VortexCrudRouteFactory.requireRoute(
                        routeResolver.getRouteForIndex(currentPathIndex), SettingsRoute.class, this);

        DataStoreConfig<ModelClass, FieldType, RepositoryType> config = route.dataStoreConfig();
        VortexCrudDataStore<FieldType, ModelClass> dataStore = config.dataStoreInstance();
        ReflectionService<FieldType> reflection = context.reflectionService();

        ModelClass entity = loadSettingsEntity(route, dataStore, routeResolver, currentPathIndex);
        boolean routeWritable = entity != null && context.canWrite(route, entity);

        VerticalLayout root = new VerticalLayout();
        root.setMaxWidth("820px");
        root.setWidthFull();
        root.setPadding(true);
        root.setSpacing(true);

        RouteHeader header = new RouteHeader(route);
        Binder<Object> binder = new Binder<>();

        HorizontalLayout headerBar = new HorizontalLayout(header);
        headerBar.setWidthFull();
        headerBar.setAlignItems(FlexComponent.Alignment.CENTER);

        if (!route.instantSave() && routeWritable) {
            Button saveBtn = new Button(root.getTranslation("button.save.title"), e -> {
                try {
                    binder.writeBean(entity);
                    dataStore.updateRecordById(entity);
                    Notification n = Notification.show(root.getTranslation("form.notification.successfully-saved"));
                    n.addThemeVariants(NotificationVariant.LUMO_SUCCESS);
                } catch (ValidationException ex) {
                    Notification n = Notification.show(root.getTranslation("form.notification.failed-to-save", ex.getMessage()));
                    n.addThemeVariants(NotificationVariant.LUMO_ERROR);
                } catch (HookValidationException ex) {
                    ex.show(root);
                }
            });
            saveBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
            saveBtn.getStyle().set("margin-inline-start", "auto");
            headerBar.add(saveBtn);
        }

        root.add(headerBar);

        if (route.subtitle() != null && !route.subtitle().isBlank()) {
            Paragraph sub = new Paragraph(root.getTranslation(route.subtitle()));
            sub.getStyle().set("margin", "0").set("color", "var(--vaadin-text-color-secondary, var(--lumo-secondary-text-color))");
            root.add(sub);
        }

        for (SettingsSection<FieldType> section : route.sections()) {
            Div sectionBox = new Div();
            sectionBox.setWidthFull();

            H3 sectionTitle = new H3(root.getTranslation(section.title()));
            sectionTitle.getStyle()
                    .set("margin", "0 0 4px 0")
                    .set("font-size", "var(--aura-font-size-s, 0.875rem)")
                    .set("text-transform", "uppercase")
                    .set("letter-spacing", "0.04em")
                    .set("color", "var(--aura-accent-text-color, var(--lumo-primary-text-color))");
            sectionBox.add(sectionTitle);

            if (section.description() != null && !section.description().isBlank()) {
                Paragraph desc = new Paragraph(root.getTranslation(section.description()));
                desc.getStyle()
                        .set("margin", "0 0 8px 0")
                        .set("font-size", "var(--aura-font-size-xs, 0.75rem)")
                        .set("color", "var(--vaadin-text-color-secondary, var(--lumo-secondary-text-color))");
                sectionBox.add(desc);
            }

            Div card = new Div();
            card.setWidthFull();
            card.getStyle()
                    .set("background", "var(--vaadin-background-container, var(--lumo-base-color))")
                    .set("border", "1px solid var(--vaadin-border-color-secondary, var(--lumo-contrast-10pct))")
                    .set("border-radius", "var(--vaadin-radius-m, 8px)")
                    .set("overflow", "hidden");

            int visibleItems = 0;
            for (SettingsItem<FieldType> item : section.items()) {
                if (!context.canRead(item)) {
                    continue;
                }
                Div row = renderRow(item, entity, route, config, dataStore, reflection, binder, routeWritable, context, routeResolver, currentPathIndex, root);
                if (visibleItems > 0) {
                    row.getStyle().set("border-top", "1px solid var(--vaadin-border-color-secondary, var(--lumo-contrast-10pct))");
                }
                card.add(row);
                visibleItems++;
            }

            if (visibleItems > 0) {
                sectionBox.add(card);
                root.add(sectionBox);
            }
        }

        if (entity != null) {
            binder.readBean(entity);
        }

        return root;
    }

    /** Checkboxes and switches stay beside their text, wider inputs move below it when there is no space. */
    private boolean isToggle(DataStoreConfig<ModelClass, FieldType, RepositoryType> config, SettingsItem<FieldType> item) {
        Field<ModelClass, FieldType, RepositoryType> field = config.fields().get(item.field());
        return field instanceof CheckboxField || field instanceof SwitchField;
    }

    @SuppressWarnings("unchecked")
    private Div renderRow(SettingsItem<FieldType> item,
                          ModelClass entity,
                          SettingsRoute<ModelClass, FieldType, RepositoryType> route,
                          DataStoreConfig<ModelClass, FieldType, RepositoryType> config,
                          VortexCrudDataStore<FieldType, ModelClass> dataStore,
                          ReflectionService<FieldType> reflection,
                          Binder<Object> binder,
                          boolean routeWritable,
                          VortexCrudContext<ModelClass, FieldType, RepositoryType> context,
                          VortexCrudPathToRouteResolver routeResolver,
                          Integer currentPathIndex,
                          Component i18nHost) {
        Div row = new Div();
        row.getStyle()
                .set("display", "flex")
                .set("align-items", "center")
                .set("justify-content", "space-between")
                .set("flex-wrap", item.field() != null && !isToggle(config, item) ? "wrap" : "nowrap")
                .set("gap", "var(--vaadin-gap-s, 8px) var(--vaadin-gap-m, 16px)")
                .set("padding", "var(--vaadin-padding-s, 12px) var(--vaadin-padding-m, 16px)");

        Div textCol = new Div();
        textCol.getStyle().set("display", "flex").set("flex-direction", "column").set("flex", "1 1 12rem").set("min-width", "0");
        Span title = new Span(i18nHost.getTranslation(item.title()));
        title.getStyle().set("font-weight", "600").set("font-size", "var(--aura-font-size-s, 0.9rem)");
        textCol.add(title);
        if (item.summary() != null && !item.summary().isBlank()) {
            Span summary = new Span(i18nHost.getTranslation(item.summary()));
            summary.getStyle()
                    .set("font-size", "var(--aura-font-size-xs, 0.8rem)")
                    .set("color", "var(--vaadin-text-color-secondary, var(--lumo-secondary-text-color))");
            textCol.add(summary);
        }
        row.add(textCol);

        if (item.subRoute() != null && !item.subRoute().isBlank()) {
            Component chevron = context.iconSet().create(VortexCrudIcon.NEXT);
            row.add(chevron);
            String target = routeResolver.buildPathUpToIndex(currentPathIndex, item.subRoute());
            AccessibleClick.makeClickable(row, () -> UI.getCurrent().navigate(target));
            return row;
        }

        if (item.field() != null && entity != null) {
            Field<ModelClass, FieldType, RepositoryType> fieldDef = config.fields().get(item.field());
            if (fieldDef != null && fieldDef.factory() != null) {
                Component input = fieldDef.factory().createComponent(config.factory(), item.field(), fieldDef, context);
                boolean editable = routeWritable && !item.readOnly() && context.canWrite(item, entity);
                if (input instanceof HasValue<?, ?> hasValue) {
                    HasValue<?, Object> typed = (HasValue<?, Object>) hasValue;
                    typed.setReadOnly(!editable);
                    if (!isToggle(config, item)) {
                        input.getElement().getStyle().set("min-width", "240px").set("max-width", "320px").set("flex-shrink", "0");
                    }
                    Class<?> modelFieldType = context.fieldTypeValidator() != null
                            ? context.fieldTypeValidator().getFieldType(entity, item.field())
                            : null;
                    context.formCreator().dataBinder().bindComponent(
                            input, item.field(), fieldDef, entity, binder, reflection, modelFieldType);
                    if (route.instantSave() && editable) {
                        typed.addValueChangeListener(event -> {
                            if (!event.isFromClient()) {
                                return;
                            }
                            try {
                                binder.writeBean(entity);
                                dataStore.updateRecordById(entity);
                                Notification n = Notification.show(i18nHost.getTranslation("form.notification.successfully-saved"));
                                n.addThemeVariants(NotificationVariant.LUMO_SUCCESS);
                            } catch (ValidationException ex) {
                                Notification n = Notification.show(i18nHost.getTranslation("form.notification.failed-to-save", ex.getMessage()));
                                n.addThemeVariants(NotificationVariant.LUMO_ERROR);
                            } catch (HookValidationException rejected) {
                                rejected.show(i18nHost);
                            }
                        });
                    }
                } else if (input instanceof HasEnabled enabled) {
                    enabled.setEnabled(editable);
                }
                row.add(input);
            }
        }
        return row;
    }

    private ModelClass loadSettingsEntity(SettingsRoute<ModelClass, FieldType, RepositoryType> route,
                                          VortexCrudDataStore<FieldType, ModelClass> dataStore,
                                          VortexCrudPathToRouteResolver routeResolver,
                                          Integer currentPathIndex) {
        if (route.recordId() != null) {
            return dataStore.getRecordById(route.recordId());
        }
        if (currentPathIndex != null && currentPathIndex > 0) {
            try {
                String parentSegment = routeResolver.getPathForIndex(currentPathIndex - 1);
                Object parentId = dataStore.parseId(parentSegment);
                ModelClass parentRecord = dataStore.getRecordById(parentId);
                if (parentRecord != null) {
                    return parentRecord;
                }
            } catch (IllegalArgumentException ignored) {
                // Parent segment is not a record ID for this store; fall back to first record.
            }
        }
        List<ModelClass> first = dataStore.getRecordsFromTable(0, 1);
        return first.isEmpty() ? null : first.getFirst();
    }

    @Override
    public boolean isContainerRoute() {
        return false;
    }
}
