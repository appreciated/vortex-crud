package com.github.appreciated.vortex_crud.security.core.strategy;

import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_crud.security.core.config.VortexCrudRoleProvider;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * Field-based role resolution strategy.
 * Resolves roles by reading from a field on the user entity (e.g., JPA @ManyToMany relationship).
 * Returns the same roles regardless of targetEntity (global roles).
 */
public class FieldBasedRoleResolutionStrategy<FieldType> implements RoleResolutionStrategy<FieldType> {

    private final FieldType rolesField;
    private final VortexCrudDataStore<FieldType, ?> rolesDataStore;
    private final FieldType roleNameField;

    public FieldBasedRoleResolutionStrategy(FieldType rolesField) {
        this(rolesField, null, null);
    }

    /**
     * Also allows new users to get a role when they sign up, which is looked up by its name.
     */
    public FieldBasedRoleResolutionStrategy(FieldType rolesField, VortexCrudDataStore<FieldType, ?> rolesDataStore, FieldType roleNameField) {
        this.rolesField = rolesField;
        this.rolesDataStore = rolesDataStore;
        this.roleNameField = roleNameField;
    }

    @Override
    public Collection<? extends GrantedAuthority> resolveRoles(ReflectionService<FieldType> reflectionService, Object userEntity, Object targetEntity) {
        if (userEntity == null) {
            return Collections.emptyList();
        }

        try {
            Object value = reflectionService.getValue(userEntity, rolesField);
            if (value == null) {
                return Collections.emptyList();
            }

            // Check if the value is actually a List before casting
            if (!(value instanceof List)) {
                return Collections.emptyList();
            }

            @SuppressWarnings("unchecked")
            List<VortexCrudRoleProvider> roles = (List<VortexCrudRoleProvider>) value;

            return roles.stream()
                    .map(VortexCrudRoleProvider::getRole)
                    .map(SimpleGrantedAuthority::new)
                    .toList();
        } catch (Exception e) {
            e.printStackTrace();
            return Collections.emptyList();
        }
    }

    @Override
    public void insertUserWithRole(ReflectionService<FieldType> reflectionService, VortexCrudDataStore<FieldType, Object> userDataStore,
                                   Object userEntity, String role) {
        if (rolesDataStore == null) {
            throw new UnsupportedOperationException("Assigning the role '" + role + "' to a new user requires the constructor with a roles datastore");
        }
        Object roleEntity = rolesDataStore.getRecordsFromTableWhereColumnEquals(roleNameField, role, 0, 1).stream()
                .filter(found -> role.equals(reflectionService.getValue(found, roleNameField))).findFirst()
                .orElseThrow(() -> new IllegalStateException("Role '" + role + "' does not exist"));
        reflectionService.setValue(userEntity, rolesField, new ArrayList<>(List.of(roleEntity)));
        userDataStore.insertRecord(userEntity);
    }
}
