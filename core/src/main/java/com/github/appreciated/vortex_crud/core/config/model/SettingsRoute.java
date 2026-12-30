package com.github.appreciated.vortex_crud.core.config.model;

import com.github.appreciated.vortex_crud.core.annotation.I18nKey;
import com.github.appreciated.vortex_crud.core.ui.factories.route.VortexCrudRouteFactory;
import com.github.appreciated.vortex_crud.core.ui.factories.route.settings.SettingsRouteFactory;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.function.SerializableSupplier;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

import java.util.List;
import java.util.Map;

/**
 * Android Preference-style settings route with categorized sections, title + summary rows,
 * inline editors bound to a {@link DataStoreConfig}, instant-save or explicit save, per-item
 * role visibility, and optional nested sub-screens.
 */
@Accessors(fluent = true)
@NoArgsConstructor
@Getter
public class SettingsRoute<ModelClass, FieldType, RepositoryType>
        implements RouteRendererMultipleChildren<ModelClass, FieldType, RepositoryType>, AccessControlled {

    @lombok.NonNull
    private DataStoreConfig<ModelClass, FieldType, RepositoryType> dataStoreConfig;

    @I18nKey
    @lombok.NonNull
    private String title;

    @I18nKey
    private String subtitle;

    /** Fixed record ID (e.g. {@code 1} for singleton app settings); if null, resolves from URL or first record. */
    private Object recordId;

    /** When true (default), each preference saves immediately on change; otherwise shows a Save button. */
    private boolean instantSave = true;

    private boolean defaultRoute;
    private boolean hiddenInMenu;
    private SerializableSupplier<Component> iconFactory;
    private VortexCrudRouteFactory<ModelClass, FieldType, RepositoryType> factory;
    private List<String> writeRoles;
    private List<String> readOnlyRoles;

    @lombok.NonNull
    private List<SettingsSection<FieldType>> sections;

    private Map<String, RouteRenderer<ModelClass, FieldType, RepositoryType>> routes;

    @Builder
    public SettingsRoute(
            @lombok.NonNull DataStoreConfig<ModelClass, FieldType, RepositoryType> dataStoreConfig,
            @lombok.NonNull String title,
            String subtitle,
            Object recordId,
            Boolean instantSave,
            boolean defaultRoute,
            boolean hiddenInMenu,
            SerializableSupplier<Component> iconFactory,
            VortexCrudRouteFactory<ModelClass, FieldType, RepositoryType> factory,
            List<String> writeRoles,
            List<String> readOnlyRoles,
            @lombok.NonNull List<SettingsSection<FieldType>> sections,
            Map<String, RouteRenderer<ModelClass, FieldType, RepositoryType>> routes) {
        this.dataStoreConfig = dataStoreConfig;
        this.title = title;
        this.subtitle = subtitle;
        this.recordId = recordId;
        this.instantSave = instantSave == null || instantSave;
        this.defaultRoute = defaultRoute;
        this.hiddenInMenu = hiddenInMenu;
        this.iconFactory = iconFactory;
        this.factory = factory != null ? factory : new SettingsRouteFactory<>();
        this.writeRoles = writeRoles;
        this.readOnlyRoles = readOnlyRoles;
        this.sections = sections;
        this.routes = routes;
    }

    @Accessors(fluent = true)
    @Getter
    @Builder
    public static class SettingsSection<FieldType> implements ValidatableConfiguration {
        @I18nKey
        @lombok.NonNull
        private final String title;
        @I18nKey
        private final String description;
        @lombok.NonNull
        private final List<SettingsItem<FieldType>> items;
    }

    @Accessors(fluent = true)
    @Getter
    @Builder
    public static class SettingsItem<FieldType> implements AccessControlled, ValidatableConfiguration {
        private final FieldType field;
        @I18nKey
        @lombok.NonNull
        private final String title;
        @I18nKey
        private final String summary;
        /** Optional child route key (in {@link SettingsRoute#routes()}) opened when clicking this row. */
        private final String subRoute;
        private final boolean readOnly;
        private final List<String> writeRoles;
        private final List<String> readOnlyRoles;
    }
}
