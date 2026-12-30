package com.github.appreciated.vortex_crud.core.ui.factories.form.elements.collection;

import com.github.appreciated.vortex_crud.core.config.model.Collection;
import com.github.appreciated.vortex_crud.core.config.model.FormRouteProvider;
import com.github.appreciated.vortex_crud.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_crud.core.config.model.StaticRouteFilter;
import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.core.ui.factories.form.elements.fields.functions.ReferenceLabels;
import com.github.appreciated.vortex_crud.core.ui.icons.VortexCrudIcon;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H4;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextArea;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAccessor;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Renders a {@link Collection} as a chronological comment stream with inline compose,
 * batch-loaded author labels, timestamps, and role/author-scoped inline edit and delete.
 * <p>
 * Writes go through the configured {@link VortexCrudDataStore} so all datastore hooks,
 * permissions, and notifications execute identically to standard forms.
 */
@CssImport("./vortex-route-header.css")
public class CommentsCollectionFactory<ModelClass, FieldType, RepositoryType>
        implements VortexCrudCollectionFactory<ModelClass, FieldType, RepositoryType> {

    private final FieldType authorField;
    private final FieldType bodyField;
    private final FieldType createdAtField;

    public CommentsCollectionFactory(FieldType authorField, FieldType bodyField, FieldType createdAtField) {
        this.authorField = authorField;
        this.bodyField = Objects.requireNonNull(bodyField, "bodyField");
        this.createdAtField = createdAtField;
    }

    @Override
    public Component createCollection(Object foreignKey,
                                      RouteRenderer<ModelClass, FieldType, RepositoryType> routeRenderer,
                                      Collection<ModelClass, FieldType, RepositoryType> collection,
                                      VortexCrudContext<ModelClass, FieldType, RepositoryType> context) {
        if (collection.oneToMany() == null) {
            throw new IllegalArgumentException("CommentsCollectionFactory requires a oneToMany collection");
        }
        VortexCrudDataStore<FieldType, ModelClass> dataStore = collection.dataStoreInstance();
        ReflectionService<FieldType> reflection = context.reflectionService();
        FieldType parentRefField = collection.oneToMany().getReferenceField(collection);
        boolean canWrite = foreignKey != null && context.canWrite(routeRenderer) && !context.isReadOnly(routeRenderer, collection);

        VerticalLayout root = new VerticalLayout();
        root.setPadding(false);
        root.setSpacing(false);
        root.setWidthFull();
        root.getStyle().setMarginTop("calc(var(--lumo-font-size-s) * 1.5)").set("gap", "var(--vaadin-gap-s, 10px)");

        H4 title = new H4(root.getTranslation(collection.label()));
        title.getStyle().set("margin", "0");
        Span countBadge = new Span();
        countBadge.getElement().getThemeList().addAll(List.of("badge", "pill", "small", "contrast"));
        HorizontalLayout header = new HorizontalLayout(title, countBadge);
        header.setAlignItems(FlexComponent.Alignment.CENTER);
        header.setWidthFull();

        Div stream = new Div();
        stream.setWidthFull();
        stream.getStyle().set("display", "flex").set("flex-direction", "column").set("gap", "var(--vaadin-gap-s, 10px)");

        Span empty = new Span(root.getTranslation(collection.emptyMessage()));
        empty.getStyle().set("color", "var(--vaadin-text-color-secondary, var(--lumo-secondary-text-color))");

        var labels = new ReferenceLabels<>(reflection, context.referenceFieldValueStrategy(), context.dataStoreUtil());
        Runnable[] reloadRef = new Runnable[1];
        reloadRef[0] = () -> {
            stream.removeAll();
            List<ModelClass> comments = loadComments(dataStore, parentRefField, foreignKey);
            countBadge.setText(String.valueOf(comments.size()));
            countBadge.setVisible(!comments.isEmpty());
            empty.setVisible(comments.isEmpty());
            if (comments.isEmpty()) {
                return;
            }
            if (authorField != null) {
                labels.load(new ArrayList<>(comments), authorField, collection.dataStoreConfig().fields().get(authorField));
            }
            for (ModelClass comment : comments) {
                stream.add(renderComment(comment, dataStore, reflection, labels, collection, canWrite, context, reloadRef[0]));
            }
        };
        reloadRef[0].run();

        root.add(header, stream, empty);

        if (canWrite) {
            TextArea compose = new TextArea();
            compose.setWidthFull();
            compose.setMinHeight("88px");
            compose.setPlaceholder(root.getTranslation(collection.emptyMessage()));
            compose.setAriaLabel(root.getTranslation(collection.label()));

            Button post = new Button(root.getTranslation("button.save.title"), context.iconSet().create(VortexCrudIcon.SAVE));
            post.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
            post.addClickListener(e -> {
                String text = compose.getValue() != null ? compose.getValue().trim() : "";
                if (text.isEmpty()) {
                    return;
                }
                try {
                    ModelClass entity = dataStore.newInstance();
                    reflection.setValue(entity, parentRefField, foreignKey);
                    reflection.setValue(entity, bodyField, text);
                    dataStore.insertRecord(entity);
                    compose.clear();
                    reloadRef[0].run();
                } catch (HookValidationException rejected) {
                    rejected.show(post);
                }
            });

            HorizontalLayout composeActions = new HorizontalLayout(post);
            composeActions.setWidthFull();
            composeActions.setJustifyContentMode(FlexComponent.JustifyContentMode.END);
            root.add(compose, composeActions);
        }

        return root;
    }

    private List<ModelClass> loadComments(VortexCrudDataStore<FieldType, ModelClass> dataStore,
                                          FieldType parentRefField, Object foreignKey) {
        if (foreignKey == null) {
            return List.of();
        }
        var filters = List.<com.github.appreciated.vortex_crud.core.config.model.RouteFilter<FieldType>>of(
                new StaticRouteFilter<>(parentRefField, foreignKey));
        if (createdAtField != null) {
            try {
                return dataStore.getRecordsFromTableWhereColumnLikeAndFiltersEqualOrdered(
                        null, null, filters, createdAtField, 0, 200);
            } catch (UnsupportedOperationException ignored) {
                // Fall back to unordered if custom store doesn't support ordered filters
            }
        }
        return dataStore.getRecordsFromTableWhereFiltersEqual(filters, 0, 200);
    }

    private Component renderComment(ModelClass comment,
                                    VortexCrudDataStore<FieldType, ModelClass> dataStore,
                                    ReflectionService<FieldType> reflection,
                                    ReferenceLabels<FieldType> labels,
                                    Collection<ModelClass, FieldType, RepositoryType> collection,
                                    boolean canWrite,
                                    VortexCrudContext<ModelClass, FieldType, RepositoryType> context,
                                    Runnable reload) {
        Div card = new Div();
        card.setWidthFull();
        card.getStyle()
                .set("padding", "var(--vaadin-padding-s, 10px) var(--vaadin-padding-m, 14px)")
                .set("border", "1px solid var(--vaadin-border-color-secondary, var(--lumo-contrast-10pct))")
                .set("border-radius", "var(--vaadin-radius-m, var(--lumo-border-radius-m, 8px))")
                .set("background", "var(--vaadin-background-container, var(--lumo-base-color))");

        String authorText = authorField != null ? formatAuthor(comment, labels, collection) : "";
        String timeText = createdAtField != null ? formatTime(reflection.getValue(comment, createdAtField)) : "";
        String bodyText = Objects.toString(reflection.getString(comment, bodyField), "");

        HorizontalLayout meta = new HorizontalLayout();
        meta.setWidthFull();
        meta.setAlignItems(FlexComponent.Alignment.CENTER);
        meta.setSpacing(true);

        if (!authorText.isBlank()) {
            Span avatar = new Span(authorText.substring(0, 1).toUpperCase());
            avatar.getStyle()
                    .set("display", "inline-flex")
                    .set("align-items", "center")
                    .set("justify-content", "center")
                    .set("width", "24px")
                    .set("height", "24px")
                    .set("border-radius", "999px")
                    .set("font-size", "0.75rem")
                    .set("font-weight", "600")
                    .set("background", "color-mix(in srgb, var(--aura-accent-text-color, var(--lumo-primary-color)) 18%, transparent)")
                    .set("color", "var(--aura-accent-text-color, var(--lumo-primary-text-color))");
            Span author = new Span(authorText);
            author.getStyle().set("font-weight", "600").set("font-size", "var(--aura-font-size-s, 0.875rem)");
            meta.add(avatar, author);
        }
        if (!timeText.isBlank()) {
            Span time = new Span(timeText);
            time.getStyle()
                    .set("font-size", "var(--aura-font-size-xs, 0.75rem)")
                    .set("color", "var(--vaadin-text-color-secondary, var(--lumo-secondary-text-color))");
            meta.add(time);
        }

        Div bodyContainer = new Div();
        bodyContainer.setWidthFull();
        Paragraph body = new Paragraph(bodyText);
        body.getStyle().set("margin", "var(--vaadin-gap-xs, 6px) 0 0 0").set("white-space", "pre-wrap");
        bodyContainer.add(body);

        if (canWrite && canModify(collection.form(), comment)) {
            HorizontalLayout actions = new HorizontalLayout();
            actions.setSpacing(false);
            actions.getStyle().set("margin-inline-start", "auto").set("gap", "4px");

            Button edit = new Button(context.iconSet().create(VortexCrudIcon.EDIT));
            edit.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL, ButtonVariant.LUMO_ICON);
            edit.setAriaLabel(card.getTranslation("button.save.title"));
            edit.addClickListener(e -> {
                bodyContainer.removeAll();
                TextArea editor = new TextArea();
                editor.setWidthFull();
                editor.setValue(bodyText);
                Button save = new Button(card.getTranslation("button.save.title"), ev -> {
                    try {
                        reflection.setValue(comment, bodyField, editor.getValue());
                        dataStore.updateRecordById(comment);
                        reload.run();
                    } catch (HookValidationException rejected) {
                        rejected.show(editor);
                    }
                });
                save.addThemeVariants(ButtonVariant.LUMO_PRIMARY, ButtonVariant.LUMO_SMALL);
                Button cancel = new Button(card.getTranslation("button.cancel.title"), ev -> reload.run());
                cancel.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
                HorizontalLayout editButtons = new HorizontalLayout(save, cancel);
                editButtons.getStyle().set("margin-top", "var(--vaadin-gap-xs, 6px)");
                bodyContainer.add(editor, editButtons);
            });

            Button delete = new Button(context.iconSet().create(VortexCrudIcon.DELETE));
            delete.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL, ButtonVariant.LUMO_ERROR, ButtonVariant.LUMO_ICON);
            delete.setAriaLabel(card.getTranslation("button.delete.title"));
            delete.addClickListener(e -> {
                try {
                    dataStore.deleteRecordById(context.dataStoreUtil().getId(comment));
                    reload.run();
                } catch (HookValidationException rejected) {
                    rejected.show(delete);
                }
            });
            actions.add(edit, delete);
            meta.add(actions);
        }

        card.add(meta, bodyContainer);
        return card;
    }

    private String formatAuthor(ModelClass comment, ReferenceLabels<FieldType> labels,
                                Collection<ModelClass, FieldType, RepositoryType> collection) {
        Object resolved = labels.of(comment, authorField, collection.dataStoreConfig().fields().get(authorField));
        return resolved != null ? resolved.toString() : "";
    }

    private String formatTime(Object value) {
        if (value instanceof LocalDateTime dt) {
            var ui = com.vaadin.flow.component.UI.getCurrent();
            var locale = ui != null && ui.getLocale() != null ? ui.getLocale() : java.util.Locale.getDefault();
            return DateTimeFormatter.ofPattern("MMM d, yyyy · HH:mm", locale).format(dt);
        }
        if (value instanceof TemporalAccessor temporal) {
            return temporal.toString();
        }
        return value != null ? value.toString() : "";
    }

    private boolean canModify(FormRouteProvider<ModelClass, FieldType, RepositoryType> form, ModelClass record) {
        return form == null || !form.isDeleteButtonHidden() && !form.forRecord(record).readOnly();
    }
}
