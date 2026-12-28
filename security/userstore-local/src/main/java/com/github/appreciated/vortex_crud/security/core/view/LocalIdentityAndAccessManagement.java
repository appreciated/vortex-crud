package com.github.appreciated.vortex_crud.security.core.view;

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
    private ExternalLogin<FieldType> externalLogin;
    private ApiKeys<ModelClass, FieldType, RepositoryType> apiKeys;


    @Override
    public List<SimpleGrantedAuthority> resolveRolesForEntity(ReflectionService<FieldType> reflectionService, Object userEntity) {
        if (roleResolutionStrategy == null) {
            return Collections.emptyList();
        }
        // Pass null as targetEntity to get global roles only
        Collection<? extends GrantedAuthority> roles = roleResolutionStrategy.resolveRoles(reflectionService, userEntity, null);
        return roles.stream()
                .map(ga -> new SimpleGrantedAuthority(Objects.requireNonNull(ga.getAuthority())))
                .toList();
    }

    @Override
    public List<? extends Serializable> resolveRolesForTarget(ReflectionService<FieldType> reflectionService, Object userEntity, Object targetEntity) {
        if (roleResolutionStrategy == null) {
            return Collections.emptyList();
        }

        // Get global roles (targetEntity = null)
        Collection<? extends GrantedAuthority> globalRoles = roleResolutionStrategy.resolveRoles(reflectionService, userEntity, null);

        // If no targetEntity provided, return global roles only
        if (targetEntity == null) {
            return globalRoles.stream()
                    .map(ga -> new SimpleGrantedAuthority(Objects.requireNonNull(ga.getAuthority())))
                    .toList();
        }

        // Get entity-specific roles (with targetEntity)
        Collection<? extends GrantedAuthority> entityRoles = roleResolutionStrategy.resolveRoles(reflectionService, userEntity, targetEntity);

        // Combine global and entity-specific roles
        List<SimpleGrantedAuthority> combined = new ArrayList<>();
        for (GrantedAuthority ga : globalRoles) {
            combined.add(new SimpleGrantedAuthority(Objects.requireNonNull(ga.getAuthority())));
        }
        for (GrantedAuthority ga : entityRoles) {
            combined.add(new SimpleGrantedAuthority(Objects.requireNonNull(ga.getAuthority())));
        }
        return combined;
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
    public boolean isSignUpEnabled() {
        return signUpEnabled;
    }
}
