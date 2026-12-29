package com.github.appreciated.vortex_crud.core.security;

import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * The signed-in user, for callbacks of the configuration such as filters and hooks.
 */
@Component
public class CurrentUser {

    // Looked up on use, because the checker itself needs the configuration
    private final ObjectProvider<VortexCrudRbacPermissionChecker<?, ?, ?>> permissionChecker;
    private final ReflectionService<?> reflectionService;

    public CurrentUser(ObjectProvider<VortexCrudRbacPermissionChecker<?, ?, ?>> permissionChecker, ReflectionService<?> reflectionService) {
        this.permissionChecker = permissionChecker;
        this.reflectionService = reflectionService;
    }

    /** The ID of the user's record, or null if nobody is signed in. */
    @SuppressWarnings("unchecked")
    public <T> T id() {
        VortexCrudRbacPermissionChecker<?, ?, ?> checker = permissionChecker.getIfAvailable();
        Object user = checker == null ? null : checker.currentUserEntity();
        return user == null ? null : (T) reflectionService.getId(user);
    }
}
