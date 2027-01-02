package com.github.appreciated.vortex_forge.core.config.model;

import com.github.appreciated.vortex_forge.core.annotation.I18nKey;
import com.github.appreciated.vortex_forge.core.annotation.UsesI18nKeys;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

import java.time.ZoneId;

/**
 * Configuration for a notification panel that displays notifications from a custom data store.
 * The notification panel appears as a bell icon in the application header with a popover containing notifications.
 * ...
 */
@Accessors(fluent = true)
@NoArgsConstructor
@AllArgsConstructor
@Builder(toBuilder = true)
@Getter
public class NotificationPanelConfiguration<ModelClass, FieldType, RepositoryType> implements ValidatableConfiguration {

    @lombok.NonNull
    private DataStoreConfig<ModelClass, FieldType, RepositoryType> dataStoreConfig;

    /** The ID of the user a notification is for. Without this field, everybody sees all notifications and marks them as read for everybody. */
    private FieldType userField;

    /** The text of a notification, or its i18n key if there is a {@link #messageParametersField}. */
    @lombok.NonNull
    private FieldType messageField;

    /** The values for the i18n key in {@link #messageField}, written with {@link NotificationParameters#of}. */
    private FieldType messageParametersField;

    /** What a notification is about, as a path in the application such as {@code projects/2/tasks/10}. Choosing the notification opens it. */
    private FieldType linkField;

    @lombok.NonNull
    private FieldType timestampField;

    /** The time zone of a {@link #timestampField} that doesn't know its own, as with {@code LocalDateTime}. Browsers show the time in the zone of the user. */
    @Builder.Default
    private ZoneId timeZone = ZoneId.systemDefault();

    private FieldType userNameField;

    private FieldType userAvatarField;

    @lombok.NonNull
    private FieldType readStatusField;

    @Builder.Default
    private Object readStatusValueForUnread = false;

    @Builder.Default
    private Object readStatusValueForRead = true;

    @Builder.Default
    private int limit = 20;

    @Builder.Default
    @I18nKey
    private String headingKey = "notifications.heading";

    @Builder.Default
    @I18nKey
    private String unreadTabKey = "notifications.unread";

    @Builder.Default
    @I18nKey
    private String allTabKey = "notifications.all";

    @Builder.Default
    @I18nKey
    private String markAllReadKey = "notifications.mark_all_read";

    @Builder.Default
    @I18nKey
    private String noNewNotificationsKey = "notifications.no_new";

    @Builder.Default
    @I18nKey
    private String ariaLabel = "notifications.heading";

    @UsesI18nKeys("notifications.show_all")
    private String showAllRoute;
}
