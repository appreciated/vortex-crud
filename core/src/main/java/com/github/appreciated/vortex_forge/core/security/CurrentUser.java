package com.github.appreciated.vortex_forge.core.security;

import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * The signed-in user, for callbacks of the configuration such as filters and hooks.
 */
@Component
public class CurrentUser {

    // Looked up on use, because the checker itself needs the configuration
    private final ObjectProvider<VortexRbacPermissionChecker<?, ?, ?>> permissionChecker;
    private final ReflectionService<?> reflectionService;

    public CurrentUser(ObjectProvider<VortexRbacPermissionChecker<?, ?, ?>> permissionChecker, ReflectionService<?> reflectionService) {
        this.permissionChecker = permissionChecker;
        this.reflectionService = reflectionService;
    }

    /** The ID of the user's record, or null if nobody is signed in. */
    @SuppressWarnings("unchecked")
    public <T> T id() {
        VortexRbacPermissionChecker<?, ?, ?> checker = permissionChecker.getIfAvailable();
        Object user = checker == null ? null : checker.currentUserEntity();
        return user == null ? null : (T) reflectionService.getId(user);
    }

    /** Whether the user has at least one of the roles. */
    public boolean hasAnyRole(String... roles) {
        VortexRbacPermissionChecker<?, ?, ?> checker = permissionChecker.getIfAvailable();
        return checker != null && checker.hasUserAnyRole(java.util.List.of(roles));
    }

    /** The title of the API key that the user signed in with, or null if they use the application itself. */
    public String apiKey() {
        VortexRbacPermissionChecker<?, ?, ?> checker = permissionChecker.getIfAvailable();
        return checker == null ? null : checker.currentApiKey();
    }
}
