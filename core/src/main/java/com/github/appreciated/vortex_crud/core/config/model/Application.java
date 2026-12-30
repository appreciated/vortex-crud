package com.github.appreciated.vortex_crud.core.config.model;

import com.github.appreciated.vortex_crud.core.annotation.I18nKey;
import com.github.appreciated.vortex_crud.core.ui.icons.VortexCrudIconSet;
import com.vaadin.flow.component.Component;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

import java.util.Map;
import java.util.Set;

@Accessors(fluent = true)
@NoArgsConstructor
@AllArgsConstructor
@Builder(toBuilder = true)
@Getter
public class Application<ModelClass, FieldType, RepositoryType> implements ValidatableConfiguration {

    @I18nKey
    @lombok.NonNull
    private String applicationName;

    private String i18nBundlePrefix;

    private IdentityAndAccessManagement<ModelClass, FieldType, RepositoryType> identityAndAccessManagement;

    private Selects selects;

    @lombok.NonNull
    private Map<String, RouteRenderer<?, ?, ?>> routes;

    /** Standalone Vaadin views explicitly open to visitors even when IAM is enabled. */
    @Builder.Default
    @lombok.NonNull
    private Set<Class<? extends Component>> publicViews = Set.of();

    /**
     * Optional notification panel configuration.
     * When provided, a notification bell icon will be displayed in the application header.
     */
    private NotificationPanelConfiguration<ModelClass, FieldType, RepositoryType> notificationPanelConfiguration;

    /** Resources published to API clients by their public name. */
    @Builder.Default
    @lombok.NonNull
    private Map<String, ApiResource<ModelClass, FieldType, RepositoryType>> apiResources = Map.of();

    @Builder.Default
    @lombok.NonNull
    private ApiVersions apiVersions = ApiVersions.startingWith("1");

    /** Icon set for built-in core controls (search, theme toggle, notifications, navigation, actions). */
    @Builder.Default
    @lombok.NonNull
    private VortexCrudIconSet iconSet = VortexCrudIconSet.vaadinDefaults();

    /** Retain the constructor used by applications without guest views. */
    public Application(String applicationName, String i18nBundlePrefix,
                       IdentityAndAccessManagement<ModelClass, FieldType, RepositoryType> identityAndAccessManagement,
                       Selects selects,
                       Map<String, RouteRenderer<?, ?, ?>> routes,
                       NotificationPanelConfiguration<ModelClass, FieldType, RepositoryType> notificationPanelConfiguration) {
        this(applicationName, i18nBundlePrefix, identityAndAccessManagement, selects,
                routes, Set.of(), notificationPanelConfiguration, Map.of(), ApiVersions.startingWith("1"),
                VortexCrudIconSet.vaadinDefaults());
    }
}
