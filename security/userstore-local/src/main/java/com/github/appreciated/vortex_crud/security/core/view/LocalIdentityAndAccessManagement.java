package com.github.appreciated.vortex_crud.security.core.view;

import java.util.stream.Stream;
import com.github.appreciated.vortex_crud.core.config.model.ApiKeys;
import com.github.appreciated.vortex_crud.core.config.model.ExternalLogin;
import com.github.appreciated.vortex_crud.core.config.model.DataStoreConfig;
import com.github.appreciated.vortex_crud.core.config.model.IdentityAndAccessManagement;
import com.github.appreciated.vortex_crud.core.config.model.InternalFormElement;
import com.github.appreciated.vortex_crud.core.config.model.Roles;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_crud.security.core.config.VortexCrudRoleProvider;
import com.github.appreciated.vortex_crud.security.core.strategy.RoleResolutionStrategy;
import com.vaadin.flow.component.Component;
import lombok.*;
import lombok.experimental.Accessors;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.io.Serializable;
import java.util.*;

@Accessors(fluent = true)
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Getter
@Setter
public class LocalIdentityAndAccessManagement<ModelClass, FieldType, RepositoryType> implements IdentityAndAccessManagement<ModelClass, FieldType, RepositoryType> {

    private DataStoreConfig<ModelClass, FieldType, RepositoryType> dataStoreConfig;
    private InternalFormElement<FieldType> username;
    private InternalFormElement<FieldType> password;
    private RoleResolutionStrategy<FieldType> roleResolutionStrategy;
    private List<InternalFormElement<FieldType>> signUpFields;
    private Class<? extends Component> loginView;
    private Class<? extends Component> signUpView;
    private Roles availableRoles;
    private List<String> defaultReadRoles;
    private List<String> defaultWriteRoles;
    private boolean signUpEnabled;
    private String signUpRole;
    private FieldType disabledField;
    private ExternalLogin<FieldType> externalLogin;
    private ApiKeys<ModelClass, FieldType, RepositoryType> apiKeys;


    @Override
    public List<SimpleGrantedAuthority> resolveRolesForEntity(ReflectionService<FieldType> reflectionService, Object userEntity) {
        return Stream.concat(assignedRoles(reflectionService, userEntity, null), externalRoles(reflectionService, userEntity)).toList();
    }

    @Override
    public List<? extends Serializable> resolveRolesForTarget(ReflectionService<FieldType> reflectionService, Object userEntity, Object targetEntity) {
        List<SimpleGrantedAuthority> globalRoles = resolveRolesForEntity(reflectionService, userEntity);
        return targetEntity == null ? globalRoles
                : Stream.concat(globalRoles.stream(), assignedRoles(reflectionService, userEntity, targetEntity)).toList();
    }

    /** @param targetEntity null for the global roles */
    private Stream<SimpleGrantedAuthority> assignedRoles(ReflectionService<FieldType> reflectionService, Object userEntity, Object targetEntity) {
        return roleResolutionStrategy == null ? Stream.empty()
                : roleResolutionStrategy.resolveRoles(reflectionService, userEntity, targetEntity).stream()
                        .map(role -> new SimpleGrantedAuthority(Objects.requireNonNull(role.getAuthority())));
    }

    private Stream<SimpleGrantedAuthority> externalRoles(ReflectionService<FieldType> reflectionService, Object userEntity) {
        String roles = externalLogin == null ? null : reflectionService.getString(userEntity, externalLogin.rolesField());
        return roles == null || roles.isBlank() ? Stream.empty() : Arrays.stream(roles.split(",")).map(SimpleGrantedAuthority::new);
    }

    @Override
    @SuppressWarnings("unchecked")
    public void insertSignedUpUser(ReflectionService<FieldType> reflectionService, Object userEntity) {
        VortexCrudDataStore<FieldType, Object> users = (VortexCrudDataStore<FieldType, Object>) dataStoreInstance();
        if (signUpRole == null) {
            users.insertRecord(userEntity);
        } else {
            roleResolutionStrategy.insertUserWithRole(reflectionService, users, userEntity, signUpRole);
        }
    }

    @Override
    public boolean isDisabled(ReflectionService<FieldType> reflectionService, Object userEntity) {
        return disabledField != null && Boolean.TRUE.equals(reflectionService.getValue(userEntity, disabledField));
    }

    @Override
    public boolean isSignUpEnabled() {
        return signUpEnabled;
    }
}
