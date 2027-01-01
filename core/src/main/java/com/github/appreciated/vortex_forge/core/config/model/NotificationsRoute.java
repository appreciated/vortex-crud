package com.github.appreciated.vortex_forge.core.config.model;

import com.github.appreciated.vortex_forge.core.annotation.I18nKey;
import com.github.appreciated.vortex_forge.core.annotation.UsesI18nKeys;
import com.github.appreciated.vortex_forge.core.ui.factories.route.VortexRouteFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.route.notifications.NotificationsRouteFactory;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.function.SerializableSupplier;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

import java.util.List;

/**
 * A page with all notifications of the user, as the {@link Application#notificationPanelConfiguration()} describes them.
 * The bell in the header links to it, whatever its path is, so that it isn't in the menu by default.
 */
@Accessors(fluent = true)
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Getter
@UsesI18nKeys({"notifications.show_all", "notifications.show_more"})
public class NotificationsRoute<ModelClass, FieldType, RepositoryType> implements RouteRenderer<ModelClass, FieldType, RepositoryType> {

    @Builder.Default
    @I18nKey
    @lombok.NonNull
    private String title = "notifications.heading";
    private boolean defaultRoute;
    @Builder.Default
    private boolean hiddenInMenu = true;
    private SerializableSupplier<Component> iconFactory;

    /** How many notifications are shown at first, and added with each click on "Show more". */
    @Builder.Default
    private int pageSize = 50;

    private List<String> writeRoles;
    private List<String> readOnlyRoles;

    @Builder.Default
    private VortexRouteFactory<ModelClass, FieldType, RepositoryType> factory = new NotificationsRouteFactory<>();

    /** The data comes from the notification panel. */
    @Override
    public DataStoreConfig<ModelClass, FieldType, RepositoryType> dataStoreConfig() {
        return null;
    }
}
