package com.github.appreciated.vortex_forge.core.ui.components;

import com.github.appreciated.vortex_forge.core.config.model.NotificationPanelConfiguration;
import com.github.appreciated.vortex_forge.core.config.model.NotificationParameters;
import com.github.appreciated.vortex_forge.core.config.model.RouteFilter;
import com.github.appreciated.vortex_forge.core.config.model.StaticRouteFilter;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_forge.core.security.VortexRbacPermissionChecker;
import com.vaadin.flow.component.messages.MessageListItem;
import jakarta.annotation.Nullable;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiFunction;

/** Reads the notifications of the current user and prepares them for a message list. */
public class NotificationEntries<ModelClass, FieldType> {

    private final NotificationPanelConfiguration<ModelClass, FieldType, ?> config;
    private final ReflectionService<FieldType> reflection;
    private final VortexRbacPermissionChecker<?, ?, ?> permissionChecker;

    public NotificationEntries(NotificationPanelConfiguration<ModelClass, FieldType, ?> config, ReflectionService<FieldType> reflection,
                               @Nullable VortexRbacPermissionChecker<?, ?, ?> permissionChecker) {
        this.config = config;
        this.reflection = reflection;
        this.permissionChecker = permissionChecker;
    }

    /** The newest notifications first. */
    public List<ModelClass> newest(boolean unreadOnly, int limit) {
        return filters(unreadOnly).map(filters -> dataStore().getLastRecordsWhereFiltersEqual(filters, config.timestampField(), limit)).orElse(List.of());
    }

    public int count(boolean unreadOnly) {
        return filters(unreadOnly).map(filters -> dataStore().countWhereFiltersEqual(filters)).orElse(0);
    }

    public boolean isUnread(ModelClass entity) {
        return config.readStatusValueForUnread().equals(reflection.getValue(entity, config.readStatusField()));
    }

    public void markRead(List<ModelClass> entities) {
        for (ModelClass entity : entities) {
            if (isUnread(entity)) {
                reflection.setValue(entity, config.readStatusField(), config.readStatusValueForRead());
                dataStore().updateRecordById(entity);
            }
        }
    }

    /** @param translate returns the text of a key with its values */
    public MessageListItem item(ModelClass entity, BiFunction<String, Object[], String> translate) {
        String message = reflection.getString(entity, config.messageField());
        if (message != null && config.messageParametersField() != null) {
            message = translate.apply(message, NotificationParameters.parse(reflection.getString(entity, config.messageParametersField())));
        }
        String user = config.userNameField() != null ? reflection.getString(entity, config.userNameField()) : null;
        String avatar = config.userAvatarField() != null ? reflection.getString(entity, config.userAvatarField()) : null;
        var item = new MessageListItem(message != null ? message : "", instant(reflection.getValue(entity, config.timestampField())), user != null ? user : "", avatar);
        if (link(entity).isPresent()) {
            item.addClassNames("vortex-notification-link");
        }
        return item;
    }

    /** What the notification is about, as a path that the UI can navigate to. */
    public Optional<String> link(ModelClass entity) {
        return Optional.ofNullable(config.linkField())
                .map(field -> reflection.getString(entity, field))
                .filter(link -> !link.isBlank())
                .map(link -> link.startsWith("/") ? link.substring(1) : link);
    }

    private VortexDataStore<FieldType, ModelClass> dataStore() {
        return config.dataStoreConfig().dataStoreInstance();
    }

    /** Empty if the notifications belong to users, but nobody is signed in. */
    private Optional<List<RouteFilter<FieldType>>> filters(boolean unreadOnly) {
        List<RouteFilter<FieldType>> filters = new ArrayList<>();
        if (config.userField() != null) {
            Object user = permissionChecker == null ? null : permissionChecker.currentUserEntity();
            if (user == null) {
                return Optional.empty();
            }
            filters.add(new StaticRouteFilter<>(config.userField(), reflection.getId(user)));
        }
        if (unreadOnly) {
            filters.add(new StaticRouteFilter<>(config.readStatusField(), config.readStatusValueForUnread()));
        }
        return Optional.of(filters);
    }

    private static Instant instant(Object value) {
        return switch (value) {
            case Instant instant -> instant;
            case LocalDateTime dateTime -> dateTime.toInstant(ZoneOffset.UTC);
            case java.util.Date date -> date.toInstant();
            case Long millis -> Instant.ofEpochMilli(millis);
            case null, default -> Instant.now();
        };
    }
}
