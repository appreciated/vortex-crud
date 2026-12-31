package com.github.appreciated.vortex_forge.security.core.config;

import com.vaadin.flow.router.NotFoundException;
import com.github.appreciated.vortex_forge.core.config.VortexDefaultRouteRedirectConfiguration;
import com.github.appreciated.vortex_forge.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_forge.core.security.VortexRbacPermissionChecker;
import com.github.appreciated.vortex_forge.core.service.VortexConfigService;
import com.github.appreciated.vortex_forge.core.service.VortexPermissionResolutionService;
import com.vaadin.flow.server.auth.AccessCheckResult;
import com.vaadin.flow.server.auth.AnonymousAllowed;
import com.vaadin.flow.server.auth.NavigationAccessChecker;
import com.vaadin.flow.server.auth.NavigationContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Custom access checker for Role-Based Access Control (RBAC) at the route level.
 * Uses VortexPermissionResolutionService for proper nested route resolution.
 */
@Component
class VortexNavigationAccessChecker<ModelClass, FieldType, RepositoryType> implements NavigationAccessChecker {

    private static final Logger LOGGER = LoggerFactory.getLogger(VortexNavigationAccessChecker.class);
    private static final Set<String> PUBLIC_ROUTES = Set.of("login", "sign-up", "access-denied");

    private final VortexConfigService<ModelClass, FieldType, RepositoryType> configService;
    private final VortexRbacPermissionChecker<ModelClass, FieldType, RepositoryType> permissionChecker;
    private final VortexPermissionResolutionService<ModelClass, FieldType, RepositoryType> resolutionService;
    private final VortexDefaultRouteRedirectConfiguration<ModelClass, FieldType, RepositoryType> defaultRouteConfig;

    public VortexNavigationAccessChecker(
            VortexConfigService<ModelClass, FieldType, RepositoryType> configService,
            VortexRbacPermissionChecker<ModelClass, FieldType, RepositoryType> permissionChecker,
            VortexPermissionResolutionService<ModelClass, FieldType, RepositoryType> resolutionService,
            VortexDefaultRouteRedirectConfiguration<ModelClass, FieldType, RepositoryType> defaultRouteConfig) {
        this.configService = configService;
        this.permissionChecker = permissionChecker;
        this.resolutionService = resolutionService;
        this.defaultRouteConfig = defaultRouteConfig;
    }

    @Override
    public AccessCheckResult check(NavigationContext context) {
        try {
            String path = context.getLocation().getPath();

            if (isPublicRoute(path)) {
                return context.allow();
            }

            if (!isIAMEnabled()) {
                return context.allow();
            }

            Class<?> target = context.getNavigationTarget();
            if (target != null && target.isAnnotationPresent(AnonymousAllowed.class)
                    && configService.configuration().publicViews().contains(target)) {
                return context.allow();
            }
            if (!permissionChecker.isAuthenticated()) {
                return isPublicPage(path) ? context.allow() : context.deny("Not authenticated");
            }

            RouteRenderer route;

            if (Objects.equals(path, "")) {
                Map.Entry<String, RouteRenderer> defaultRouteEntry = defaultRouteConfig.getDefaultRouteEntry();
                if (defaultRouteEntry != null) {
                    route = defaultRouteEntry.getValue();
                } else {
                    return context.allow();
                }
            } else {
                route = resolutionService.resolveRouteForPath(path);
            }

            // If route is null, it's not managed by vortex-forge, allow it
            if (route == null) {
                return context.allow();
            }

            if (route.publicAccess() || permissionChecker.hasUserReadAccessToRoute(route)) {
                return context.allow();
            }

            return context.deny("Insufficient permissions");
        } catch (NotFoundException e) {
            return context.deny("Page not found");
        } catch (Exception e) {
            LOGGER.error("Access check failed, denying navigation to '{}'", context.getLocation().getPath(), e);
            return context.deny("Access check failed");
        }
    }

    private boolean isPublicPage(String path) {
        if (path.isEmpty()) {
            var defaultRoute = defaultRouteConfig.getDefaultRouteEntry();
            return defaultRoute != null && defaultRoute.getValue().publicAccess();
        }
        var route = configService.configuration().routes().get(path.split("/", 2)[0]);
        return route != null && route.publicAccess();
    }

    /**
     * Checks if the given path is a public route that should always be accessible.
     *
     * @param path The navigation path
     * @return true if the path is a public route, false otherwise
     */
    private boolean isPublicRoute(String path) {
        return PUBLIC_ROUTES.contains(path.split("/", 2)[0]);
    }

    /**
     * Checks if Identity and Access Management is enabled in the configuration.
     *
     * @return true if IAM is enabled, false otherwise
     */
    private boolean isIAMEnabled() {
        if (configService == null || configService.configuration() == null) {
            return false;
        }
        return configService.configuration().identityAndAccessManagement() != null;
    }
}
