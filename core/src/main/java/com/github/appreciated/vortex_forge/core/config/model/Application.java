package com.github.appreciated.vortex_forge.core.config.model;

import com.github.appreciated.vortex_forge.core.annotation.UsesI18nKeys;
import com.github.appreciated.vortex_forge.core.annotation.I18nKey;
import com.github.appreciated.vortex_forge.core.ui.icons.VortexIconSet;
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
@UsesI18nKeys({"not-found.title", "not-found.message", "not-found.home"})
public class Application<ModelClass, FieldType, RepositoryType> implements ValidatableConfiguration {

    @I18nKey
    @lombok.NonNull
    private String applicationName;

    /** Optional URL/path to the application logo (e.g. {@code "VAADIN/branding/logo.png"}), shown on login pages. */
    private String applicationLogo;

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
    private VortexIconSet iconSet = VortexIconSet.vaadinDefaults();

    /**
     * Optional URL prefix (for example {@code "admin"}) scoping all generated CRUD routes and internal links
     * under a subpath of a larger Spring Boot / Vaadin application.
     */
    private String basePath;

    /** Optional initial width of the navigation drawer (for example {@code "280px"}). Users can resize it and keep the width in a cookie. */
    private String menuWidth;

    /** Optional default width of docked side forms (for example {@code "480px"}). Users can resize it and keep the width in a cookie. */
    private String dockWidth;

    /** Retain the constructor used by applications without guest views. */
    public Application(String applicationName, String i18nBundlePrefix,
                       IdentityAndAccessManagement<ModelClass, FieldType, RepositoryType> identityAndAccessManagement,
                       Selects selects,
                       Map<String, RouteRenderer<?, ?, ?>> routes,
                       NotificationPanelConfiguration<ModelClass, FieldType, RepositoryType> notificationPanelConfiguration) {
        this(applicationName, null, i18nBundlePrefix, identityAndAccessManagement, selects,
                routes, Set.of(), notificationPanelConfiguration, Map.of(), ApiVersions.startingWith("1"),
                VortexIconSet.vaadinDefaults(), null, null, null);
    }

    /** Returns {@link #basePath} without leading or trailing slashes, or {@code ""} when unset. */
    public String normalizedBasePath() {
        if (basePath == null || basePath.isBlank()) {
            return "";
        }
        String trimmed = basePath.trim();
        while (trimmed.startsWith("/")) trimmed = trimmed.substring(1);
        while (trimmed.endsWith("/")) trimmed = trimmed.substring(0, trimmed.length() - 1);
        return trimmed;
    }

    /** Prepends {@link #normalizedBasePath()} to a relative route path when configured. */
    public String prefixedPath(String relativePath) {
        String base = normalizedBasePath();
        String rel = relativePath == null ? "" : relativePath;
        while (rel.startsWith("/")) rel = rel.substring(1);
        if (base.isEmpty()) return rel;
        return rel.isEmpty() ? base : base + "/" + rel;
    }
}
