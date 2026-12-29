package com.github.appreciated.vortex_crud.core.config.model;

import com.github.appreciated.vortex_crud.core.annotation.UsesI18nKeys;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.vaadin.flow.component.Component;

import java.io.Serializable;
import java.util.List;

@UsesI18nKeys("form.password.keep-current")
public interface IdentityAndAccessManagement<ModelClass, FieldType, RepositoryType> extends HasDataStore<FieldType, ModelClass>, ValidatableConfiguration {

    DataStoreConfig<ModelClass, FieldType, RepositoryType> dataStoreConfig();

    @Override
    default VortexCrudDataStore<FieldType, ModelClass> dataStoreInstance() {
        return dataStoreConfig() != null ? dataStoreConfig().dataStoreInstance() : null;
    }

    List<InternalFormElement<FieldType>> signUpFields();

    Class<? extends Component> loginView();

    Class<? extends Component> signUpView();

    InternalFormElement<FieldType> username();

    InternalFormElement<FieldType> password();

    boolean isSignUpEnabled();

    /**
     * The role new users get when they sign up. Without it, an account has no role until someone assigns one,
     * and the login tells the user that it still has to be approved.
     */
    default String signUpRole() {
        return null;
    }

    /**
     * Saves a user who signed up, together with the {@link #signUpRole()} if there is one.
     * Must run in a transaction when a role is configured, so that no user is saved without it.
     */
    @SuppressWarnings("unchecked")
    default void insertSignedUpUser(ReflectionService<FieldType> reflectionService, Object userEntity) {
        if (signUpRole() != null) {
            throw new UnsupportedOperationException(getClass().getSimpleName() + " cannot assign a sign-up role");
        }
        dataStoreInstance().insertRecord((ModelClass) userEntity);
    }

    /** Replaces the login and sign-up of the framework. Null if users sign in with a password. */
    default ExternalLogin<FieldType> externalLogin() {
        return null;
    }

    /** Disabled users can't sign in or use the APIs, and their open sessions end with the next request. */
    default boolean isDisabled(ReflectionService<FieldType> reflectionService, Object userEntity) {
        return false;
    }

    /** Required to publish API resources, because API clients only sign in with keys. */
    default ApiKeys<ModelClass, FieldType, RepositoryType> apiKeys() {
        return null;
    }

    Roles availableRoles();

    List<String> defaultReadRoles();

    List<String> defaultWriteRoles();

    List<? extends Serializable> resolveRolesForEntity(ReflectionService<FieldType> reflectionService, Object userEntity);

    /**
     * Resolves roles for a specific target entity (context).
     * By default delegates to global role resolution.
     *
     * @param reflectionService the reflection service
     * @param userEntity        the user entity
     * @param targetEntity      the target entity (context)
     * @return list of roles/authorities
     */
    default List<? extends Serializable> resolveRolesForTarget(ReflectionService<FieldType> reflectionService, Object userEntity, Object targetEntity) {
        return resolveRolesForEntity(reflectionService, userEntity);
    }
}
