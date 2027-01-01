package com.github.appreciated.vortex_forge.security.core.config;

import com.github.appreciated.vortex_forge.core.config.model.AccessControlled;
import com.github.appreciated.vortex_forge.core.config.model.Field;
import com.github.appreciated.vortex_forge.core.config.model.IdentityAndAccessManagement;
import com.github.appreciated.vortex_forge.core.security.VortexRbacPermissionChecker;
import com.github.appreciated.vortex_forge.core.service.VortexConfigService;
import com.github.appreciated.vortex_forge.security.core.service.LocalStorageUserContextService;
import com.github.appreciated.vortex_forge.security.core.service.ApiKeyDetails;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Component for checking Role-Based Access Control (RBAC) permissions.
 * Used by both route-level and field-level authorization checks.
 * Implements the core interface to avoid circular dependencies.
 */
@Component
public class LocalStorageVortexRbacPermissionChecker<ModelClass, FieldType, RepositoryType>
        implements VortexRbacPermissionChecker<ModelClass, FieldType, RepositoryType> {

    private final LocalStorageUserContextService<ModelClass, FieldType, RepositoryType> userContextService;
    private final VortexConfigService<ModelClass, FieldType, RepositoryType> configService;

    public LocalStorageVortexRbacPermissionChecker(
            LocalStorageUserContextService<ModelClass, FieldType, RepositoryType> userContextService,
            VortexConfigService<ModelClass, FieldType, RepositoryType> configService) {
        this.userContextService = userContextService;
        this.configService = configService;
    }

    @Override
    public boolean isAuthenticated() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) {
            return false;
        }

        return auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal());
    }

    /**
     * Gets the current authenticated user entity from the data store.
     * Delegates to LocalUserContextService.
     */
    @Override
    public Object currentUserEntity() {
        return userContextService.currentUserEntity();
    }

    @Override
    public String currentApiKey() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getDetails() instanceof ApiKeyDetails key ? key.title() : null;
    }

    /**
     * Gets the current user's roles from LocalUserContextService.
     *
     * @return Set of role names for the current user, or empty set if not authenticated
     */
    private Set<String> getCurrentUserRoles() {
        return userContextService.currentUserRoles();
    }

    private Set<String> getCurrentUserRoles(Object context) {
        if (context == null) {
            return getCurrentUserRoles();
        }
        Object userEntity = userContextService.currentUserEntity();
        if (userEntity == null) {
            return Collections.emptySet();
        }
        return userContextService.resolveRolesForTarget(userEntity, context).stream()
                .map(SimpleGrantedAuthority::getAuthority)
                .collect(Collectors.toSet());
    }

    @Override
    public boolean hasUserWriteAccessToRoute(AccessControlled resource) {
        return hasUserWriteAccessToRoute(resource, null);
    }

    @Override
    public boolean hasUserWriteAccessToRoute(AccessControlled resource, Object context) {
        if (resource == null) {
            return false;
        }

        List<String> writeRoles = resource.writeRoles();
        if (writeRoles == null || writeRoles.isEmpty()) {
            IdentityAndAccessManagement<ModelClass, FieldType, RepositoryType> iam = null;
            if (configService.configuration() != null) {
                iam = configService.configuration().identityAndAccessManagement();
            }
            if (iam != null) {
                writeRoles = iam.defaultWriteRoles();
            }
        }

        // If still no write roles are defined, deny access by default
        if (writeRoles == null || writeRoles.isEmpty()) {
            return false;
        }

        Set<String> userRoles = getCurrentUserRoles(context);
        if (userRoles.isEmpty()) {
            return false;
        }

        return userRoles.stream().anyMatch(writeRoles::contains);
    }

    @Override
    public boolean hasUserReadAccessToRoute(AccessControlled resource) {
        if (resource == null) {
            return false;
        }

        List<String> writeRoles = resource.writeRoles();
        List<String> readOnlyRoles = resource.readOnlyRoles();

        IdentityAndAccessManagement<ModelClass, FieldType, RepositoryType> iam = null;
        if (configService.configuration() != null) {
            iam = configService.configuration().identityAndAccessManagement();
        }

        if ((writeRoles == null || writeRoles.isEmpty()) && iam != null) {
            writeRoles = iam.defaultWriteRoles();
        }
        if ((readOnlyRoles == null || readOnlyRoles.isEmpty()) && iam != null) {
            readOnlyRoles = iam.defaultReadRoles();
        }

        // If neither write nor read roles are defined, deny access by default
        boolean hasWriteRoles = writeRoles != null && !writeRoles.isEmpty();
        boolean hasReadOnlyRoles = readOnlyRoles != null && !readOnlyRoles.isEmpty();

        if (!hasWriteRoles && !hasReadOnlyRoles) {
            return false;
        }

        Set<String> userRoles = getCurrentUserRoles();
        if (userRoles.isEmpty()) {
            return false;
        }

        boolean hasWriteAccess = hasWriteRoles && userRoles.stream().anyMatch(writeRoles::contains);
        boolean hasReadAccess = hasReadOnlyRoles && userRoles.stream().anyMatch(readOnlyRoles::contains);

        return hasWriteAccess || hasReadAccess;
    }

    @Override
    public boolean hasUserAnyRole(Collection<String> roles) {
        return getCurrentUserRoles().stream().anyMatch(roles::contains);
    }

    @Override
    public FieldAccessLevel getUserFieldAccess(AccessControlled route, Field<ModelClass, FieldType, RepositoryType> field) {
        if (route == null || field == null) {
            return FieldAccessLevel.NONE;
        }

        if (!hasUserReadAccessToRoute(route)) {
            return FieldAccessLevel.NONE;
        }

        Set<String> userRoles = getCurrentUserRoles();
        if (userRoles.isEmpty()) {
            return FieldAccessLevel.NONE;
        }

        List<String> fieldWriteRoles = field.writeRoles();
        List<String> fieldReadOnlyRoles = field.readOnlyRoles();

        // If no field-level permissions are defined, inherit from route
        boolean hasFieldWriteRoles = fieldWriteRoles != null && !fieldWriteRoles.isEmpty();
        boolean hasFieldReadOnlyRoles = fieldReadOnlyRoles != null && !fieldReadOnlyRoles.isEmpty();

        if (!hasFieldWriteRoles && !hasFieldReadOnlyRoles) {
            // No field-level permissions, inherit from route permissions
            if (hasUserWriteAccessToRoute(route)) {
                return FieldAccessLevel.WRITE;
            } else if (hasUserReadAccessToRoute(route)) {
                // User has read-only access to route (but not write)
                return FieldAccessLevel.READ_ONLY;
            } else {
                return FieldAccessLevel.NONE;
            }
        }

        boolean hasFieldWriteAccess = hasFieldWriteRoles && userRoles.stream().anyMatch(fieldWriteRoles::contains);
        if (hasFieldWriteAccess) {
            // Also verify user has write access to the route
            return hasUserWriteAccessToRoute(route) ? FieldAccessLevel.WRITE : FieldAccessLevel.READ_ONLY;
        }

        boolean hasFieldReadAccess = hasFieldReadOnlyRoles && userRoles.stream().anyMatch(fieldReadOnlyRoles::contains);
        if (hasFieldReadAccess) {
            return FieldAccessLevel.READ_ONLY;
        }

        // User has access to route but not to this specific field
        return FieldAccessLevel.NONE;
    }
}
