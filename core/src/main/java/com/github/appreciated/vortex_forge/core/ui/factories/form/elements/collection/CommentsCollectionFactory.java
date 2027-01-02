package com.github.appreciated.vortex_forge.core.ui.factories.form.elements.collection;

import com.vaadin.flow.component.messages.MessageInputI18n;
import com.github.appreciated.vortex_forge.core.annotation.UsesI18nKeys;
import com.github.appreciated.vortex_forge.core.config.model.Collection;
import com.github.appreciated.vortex_forge.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_forge.core.config.model.StaticRouteFilter;
import com.github.appreciated.vortex_forge.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.functions.ReferenceLabels;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.H4;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.messages.MessageInput;
import com.vaadin.flow.component.messages.MessageList;
import com.vaadin.flow.component.messages.MessageListItem;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Renders a one-to-many child {@link Collection} as a chronological comment stream using Vaadin's
 * native {@link MessageList} and {@link MessageInput} components.
 */
@UsesI18nKeys({"comments.message", "comments.send"})
public class CommentsCollectionFactory<ModelClass, FieldType, RepositoryType>
        implements VortexCollectionFactory<ModelClass, FieldType, RepositoryType> {

    private final FieldType bodyField;
    private final FieldType authorField;
    private final FieldType createdAtField;

    public CommentsCollectionFactory(FieldType bodyField, FieldType authorField, FieldType createdAtField) {
        this.bodyField = Objects.requireNonNull(bodyField, "bodyField");
        this.authorField = authorField;
        this.createdAtField = createdAtField;
    }

    @Override
    public Component createCollection(Object foreignKey,
                                      RouteRenderer<ModelClass, FieldType, RepositoryType> routeRenderer,
                                      Collection<ModelClass, FieldType, RepositoryType> collection,
                                      VortexContext<ModelClass, FieldType, RepositoryType> context) {
        if (collection.oneToMany() == null) {
            throw new IllegalArgumentException("CommentsCollectionFactory requires a oneToMany collection");
        }
        VortexDataStore<FieldType, ModelClass> dataStore = collection.dataStoreInstance();
        ReflectionService<FieldType> reflection = context.reflectionService();
        FieldType parentRefField = collection.oneToMany().getReferenceField(collection);
        boolean canWrite = foreignKey != null && context.canWrite(routeRenderer) && !context.isReadOnly(routeRenderer, collection);

        VerticalLayout root = new VerticalLayout();
        root.addClassName("vortex-comments-section");
        root.setPadding(false);
        root.setSpacing(false);
        root.setWidthFull();
        root.getStyle().set("gap", "var(--vaadin-gap-s, 8px)");

        H4 title = new H4(root.getTranslation(collection.label()));
        title.getStyle().set("margin", "0");
        Span countBadge = new Span();
        countBadge.getElement().getThemeList().addAll(List.of("badge", "pill", "small", "contrast"));
        HorizontalLayout header = new HorizontalLayout(title, countBadge);
        header.setAlignItems(FlexComponent.Alignment.CENTER);
        header.setWidthFull();

        MessageList messageList = new MessageList();
        messageList.setWidthFull();

        Span empty = new Span(root.getTranslation(collection.emptyMessage()));
        empty.getStyle().set("color", "var(--vaadin-text-color-secondary, var(--lumo-secondary-text-color))");

        var labels = new ReferenceLabels<>(reflection, context.referenceFieldValueStrategy(), context.dataStoreUtil());
        Runnable reload = () -> {
            List<ModelClass> comments = loadComments(dataStore, parentRefField, foreignKey);
            countBadge.setText(String.valueOf(comments.size()));
            countBadge.setVisible(!comments.isEmpty());
            empty.setVisible(comments.isEmpty());
            messageList.setVisible(!comments.isEmpty());
            if (comments.isEmpty()) {
                messageList.setItems(List.of());
                return;
            }
            if (authorField != null) {
                labels.load(new ArrayList<>(comments), authorField, collection.dataStoreConfig().fields().get(authorField));
            }
            List<MessageListItem> items = new ArrayList<>(comments.size());
            for (ModelClass comment : comments) {
                String body = Objects.toString(reflection.getString(comment, bodyField), "");
                Instant time = createdAtField != null ? toInstant(reflection.getValue(comment, createdAtField)) : null;
                String author = authorField != null ? formatAuthor(comment, labels, collection) : "";
                MessageListItem item = new MessageListItem(body, time, author);
                if (!author.isBlank()) {
                    item.setUserColorIndex(Math.abs(author.hashCode()) % 7);
                }
                items.add(item);
            }
            messageList.setItems(items);
        };
        reload.run();

        root.add(header, messageList, empty);

        if (canWrite) {
            MessageInput input = new MessageInput();
            input.setWidthFull();
            input.setI18n(new MessageInputI18n().setMessage(root.getTranslation("comments.message")).setSend(root.getTranslation("comments.send")));
            input.addSubmitListener(event -> {
                String text = event.getValue() != null ? event.getValue().trim() : "";
                if (text.isEmpty()) {
                    return;
                }
                try {
                    ModelClass entity = dataStore.newInstance();
                    reflection.setValue(entity, parentRefField, foreignKey);
                    reflection.setValue(entity, bodyField, text);
                    dataStore.insertRecord(entity);
                    reload.run();
                } catch (HookValidationException rejected) {
                    rejected.show(input);
                }
            });
            root.add(input);
        }

        return root;
    }

    private List<ModelClass> loadComments(VortexDataStore<FieldType, ModelClass> dataStore,
                                          FieldType parentRefField, Object foreignKey) {
        if (foreignKey == null) {
            return List.of();
        }
        var filters = List.<com.github.appreciated.vortex_forge.core.config.model.RouteFilter<FieldType>>of(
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

    private String formatAuthor(ModelClass comment, ReferenceLabels<FieldType> labels,
                                Collection<ModelClass, FieldType, RepositoryType> collection) {
        Object value = labels.of(comment, authorField, collection.dataStoreConfig().fields().get(authorField));
        return value != null ? value.toString() : "";
    }

    private static Instant toInstant(Object raw) {
        if (raw == null) {
            return null;
        }
        if (raw instanceof Instant instant) {
            return instant;
        }
        if (raw instanceof LocalDateTime ldt) {
            return ldt.atZone(ZoneId.systemDefault()).toInstant();
        }
        if (raw instanceof OffsetDateTime odt) {
            return odt.toInstant();
        }
        if (raw instanceof ZonedDateTime zdt) {
            return zdt.toInstant();
        }
        return null;
    }
}
