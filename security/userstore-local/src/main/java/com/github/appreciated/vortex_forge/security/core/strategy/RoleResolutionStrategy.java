package com.github.appreciated.vortex_forge.security.core.strategy;

import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;
import org.springframework.security.core.GrantedAuthority;

import java.util.Collection;

public interface RoleResolutionStrategy<FieldType> {
    Collection<? extends GrantedAuthority> resolveRoles(ReflectionService<FieldType> reflectionService, Object userEntity, Object targetEntity);

    /**
     * Saves a new user together with a global role.
     */
    default void insertUserWithRole(ReflectionService<FieldType> reflectionService, VortexDataStore<FieldType, Object> userDataStore,
                                    Object userEntity, String role) {
        throw new UnsupportedOperationException(getClass().getSimpleName() + " cannot assign the role '" + role + "' to a new user");
    }
}
