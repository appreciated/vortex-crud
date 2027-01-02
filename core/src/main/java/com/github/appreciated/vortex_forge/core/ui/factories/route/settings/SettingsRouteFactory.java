package com.github.appreciated.vortex_forge.core.ui.factories.route.settings;

import java.util.Map;
import java.util.HashMap;
import com.github.appreciated.vortex_forge.core.ui.factories.route.form.FormRouteSupport;
import com.github.appreciated.vortex_forge.core.config.model.fields.MarkDownField;
import com.github.appreciated.vortex_forge.core.config.model.fields.MultiSelectValueField;
import com.github.appreciated.vortex_forge.core.config.model.fields.TextAreaField;
import com.vaadin.flow.component.HasPlaceholder;
import com.vaadin.flow.component.dependency.CssImport;
import com.github.appreciated.vortex_forge.core.config.model.fields.SwitchField;
import com.github.appreciated.vortex_forge.core.config.model.fields.CheckboxField;
import com.github.appreciated.vortex_forge.core.config.DetailRouteSetting;
import com.github.appreciated.vortex_forge.core.config.VortexPathToRouteResolver;
import com.github.appreciated.vortex_forge.core.config.model.DataStoreConfig;
import com.github.appreciated.vortex_forge.core.config.model.Field;
import com.github.appreciated.vortex_forge.core.config.model.SettingsRoute;
import com.github.appreciated.vortex_forge.core.config.model.SettingsRoute.SettingsItem;
import com.github.appreciated.vortex_forge.core.config.model.SettingsRoute.SettingsSection;
import com.github.appreciated.vortex_forge.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.github.appreciated.vortex_forge.core.ui.components.AccessibleClick;
import com.github.appreciated.vortex_forge.core.ui.components.RouteHeader;
import com.github.appreciated.vortex_forge.core.ui.icons.VortexIcon;
import com.github.appreciated.vortex_forge.core.ui.factories.route.VortexRouteFactory;
import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ComponentEventListener;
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
import com.vaadin.flow.data.binder.Binder;
import com.vaadin.flow.data.binder.ValidationException;
import jakarta.annotation.Nullable;

import java.util.List;

/**
 * Renders a {@link SettingsRoute} as categorized Android Preference-style rows with inline controls
 * or nested sub-screen navigation.
 */
@CssImport("./vortex-settings.css")
public class SettingsRouteFactory<ModelClass, FieldType, RepositoryType>
        implements VortexRouteFactory<ModelClass, FieldType, RepositoryType> {

    @Override
    @SuppressWarnings("unchecked")
    public Component renderRoute(VortexContext<ModelClass, FieldType, RepositoryType> context,
                                 Integer currentPathIndex,
                                 VortexPathToRouteResolver routeResolver,
                                 @Nullable DetailRouteSetting detailRouteSetting) {
        SettingsRoute<ModelClass, FieldType, RepositoryType> route =
                (SettingsRoute<ModelClass, FieldType, RepositoryType>) VortexRouteFactory.requireRoute(
                        routeResolver.getRouteForIndex(currentPathIndex), SettingsRoute.class, this);

        DataStoreConfig<ModelClass, FieldType, RepositoryType> config = route.dataStoreConfig();
        VortexDataStore<FieldType, ModelClass> dataStore = config != null ? config.dataStoreInstance() : null;
        ReflectionService<FieldType> reflection = context.reflectionService();

        ModelClass entity = dataStore != null ? loadSettingsEntity(route, dataStore, routeResolver, currentPathIndex) : null;
        boolean routeWritable = entity != null && context.canWrite(route, entity);

        var root = new FormRouteSupport.GuardedFormLayout();
        root.setPadding(false);
        root.setSpacing(false);
        root.addClassName("vortex-settings");

        RouteHeader header = new RouteHeader(route);
        Binder<Object> binder = new Binder<>();
        Map<FieldType, Component> inputs = new HashMap<>();

        Div headerBar = new Div(header);
        headerBar.addClassName("vortex-settings-header");

        if (!route.instantSave() && routeWritable) {
            Button saveBtn = new Button(root.getTranslation("button.save.title"), e -> {
                try {
                    HookValidationException.clearComponentErrors(inputs);
                    binder.writeBean(entity);
                    dataStore.updateRecordById(entity);
                    binder.readBean(entity);
                    root.markClean();
                    Notification n = Notification.show(root.getTranslation("form.notification.successfully-saved"));
                    n.addThemeVariants(NotificationVariant.LUMO_SUCCESS);
                } catch (ValidationException ex) {
                    Notification n = Notification.show(root.getTranslation("form.notification.invalid"));
                    n.addThemeVariants(NotificationVariant.LUMO_ERROR);
                } catch (HookValidationException ex) {
                    ex.applyToComponents(inputs);
                    ex.show(root);
                }
            });
            saveBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
            header.add(root.unsavedBadge());
            headerBar.add(saveBtn);
            root.trackChanges(binder, true);
        }

        root.add(headerBar);

        String subtitle = (dataStore == null || routeWritable) ? route.subtitle() : "settings.read-only";
        if (subtitle != null && !subtitle.isBlank()) {
            Paragraph sub = new Paragraph(root.getTranslation(subtitle));
            sub.addClassName("vortex-settings-subtitle");
            headerBar.add(sub);
        }

        for (SettingsSection<FieldType> section : route.sections()) {
            Div sectionBox = new Div();

            H3 sectionTitle = new H3(root.getTranslation(section.title()));
            sectionTitle.addClassName("vortex-settings-section-title");
            sectionBox.add(sectionTitle);

            if (section.description() != null && !section.description().isBlank()) {
                Paragraph desc = new Paragraph(root.getTranslation(section.description()));
                desc.addClassName("vortex-settings-section-description");
                sectionBox.add(desc);
            }

            Div card = new Div();
            card.addClassName("vortex-settings-card");

            for (SettingsItem<FieldType> item : section.items()) {
                if (!context.canRead(item)) {
                    continue;
                }
                card.add(renderRow(item, entity, route, config, dataStore, reflection, binder, inputs, routeWritable, context, routeResolver, currentPathIndex, root));
            }

            if (card.getComponentCount() > 0) {
                sectionBox.add(card);
                root.add(sectionBox);
            }
        }

        if (entity != null) {
            binder.readBean(entity);
        }

        return root;
    }

    /** Checkboxes and switches stay beside their text, other inputs move below it when there is no space. */
    private boolean isToggle(DataStoreConfig<ModelClass, FieldType, RepositoryType> config, SettingsItem<FieldType> item) {
        Field<ModelClass, FieldType, RepositoryType> field = config.fields().get(item.field());
        return field instanceof CheckboxField || field instanceof SwitchField;
    }

    /** Long texts and groups of options are always below their text. */
    private boolean isWide(DataStoreConfig<ModelClass, FieldType, RepositoryType> config, SettingsItem<FieldType> item) {
        Field<ModelClass, FieldType, RepositoryType> field = config.fields().get(item.field());
        return field instanceof TextAreaField || field instanceof MarkDownField || field instanceof MultiSelectValueField;
    }

    @SuppressWarnings("unchecked")
    private Div renderRow(SettingsItem<FieldType> item,
                          ModelClass entity,
                          SettingsRoute<ModelClass, FieldType, RepositoryType> route,
                          DataStoreConfig<ModelClass, FieldType, RepositoryType> config,
                          VortexDataStore<FieldType, ModelClass> dataStore,
                          ReflectionService<FieldType> reflection,
                          Binder<Object> binder,
                          Map<FieldType, Component> inputs,
                          boolean routeWritable,
                          VortexContext<ModelClass, FieldType, RepositoryType> context,
                          VortexPathToRouteResolver routeResolver,
                          Integer currentPathIndex,
                          Component i18nHost) {
        Div row = new Div();
        row.addClassName("vortex-setting");

        Div textCol = new Div();
        textCol.addClassName("vortex-setting-text");
        Span title = new Span(i18nHost.getTranslation(item.title()));
        title.addClassName("vortex-setting-title");
        textCol.add(title);
        if (item.summary() != null && !item.summary().isBlank()) {
            Span summary = new Span(i18nHost.getTranslation(item.summary()));
            summary.addClassName("vortex-setting-summary");
            textCol.add(summary);
        }
        row.add(textCol);

        if (item.subRoute() != null && !item.subRoute().isBlank()) {
            row.addClassName("vortex-setting--link");
            Component chevron = context.iconSet().create(VortexIcon.NEXT);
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
                    if (!editable && input instanceof HasPlaceholder empty) {
                        empty.setPlaceholder("–");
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
                                Notification n = Notification.show(i18nHost.getTranslation("form.notification.invalid"));
                                n.addThemeVariants(NotificationVariant.LUMO_ERROR);
                            } catch (HookValidationException rejected) {
                                rejected.show(i18nHost);
                            }
                        });
                    }
                } else if (input instanceof HasEnabled enabled) {
                    enabled.setEnabled(editable);
                }
                input.addClassName("vortex-setting-input");
                inputs.put(item.field(), input);
                if (isToggle(config, item)) {
                    row.addClassName("vortex-setting--toggle");
                } else if (isWide(config, item)) {
                    row.addClassName("vortex-setting--wide");
                }
                row.add(input);
            }
        }
        return row;
    }

    /** Leads back to the settings if the route at this index was opened from them, otherwise null. */
    @Nullable
    public static ComponentEventListener<ClickEvent<Button>> backToSettings(VortexPathToRouteResolver routeResolver, int index) {
        return index > 0 && routeResolver.getRouteForIndex(index - 1) instanceof SettingsRoute<?, ?, ?>
                ? event -> UI.getCurrent().navigate(routeResolver.buildPathUpToIndex(index - 1, null))
                : null;
    }

    private ModelClass loadSettingsEntity(SettingsRoute<ModelClass, FieldType, RepositoryType> route,
                                          VortexDataStore<FieldType, ModelClass> dataStore,
                                          VortexPathToRouteResolver routeResolver,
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
