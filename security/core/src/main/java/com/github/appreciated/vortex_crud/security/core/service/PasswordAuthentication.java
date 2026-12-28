package com.github.appreciated.vortex_crud.security.core.service;

import org.springframework.security.authentication.DisabledException;
import com.github.appreciated.vortex_crud.core.config.model.IdentityAndAccessManagement;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** Checks credentials against the user datastore, for the login view and for API clients. */
public class PasswordAuthentication<ModelClass, FieldType, RepositoryType> {

    private final IdentityAndAccessManagement<ModelClass, FieldType, RepositoryType> userManagement;
    private final ReflectionService<FieldType> reflectionService;
    private final PasswordEncoder passwordEncoder;

    public PasswordAuthentication(IdentityAndAccessManagement<ModelClass, FieldType, RepositoryType> userManagement,
                                  ReflectionService<FieldType> reflectionService, PasswordEncoder passwordEncoder) {
        this.userManagement = userManagement;
        this.reflectionService = reflectionService;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Returns an empty result if there is no user management, the user is unknown or the password is wrong.
     *
     * @throws DisabledException if the password is right, but the user is disabled
     */
    public Optional<UsernamePasswordAuthenticationToken> authenticate(String username, String password) {
        return findUser(username)
                .filter(user -> hasPassword(user, password))
                .map(user -> tokenFor(user, username, password));
    }

    /** Also accepts an API key of the user in place of the password. */
    public Optional<UsernamePasswordAuthenticationToken> authenticateApiClient(String username, String secret) {
        return findUser(username)
                .filter(user -> hasApiKey(user, secret) || hasPassword(user, secret))
                .filter(this::hasSignedInRecently)
                .map(user -> tokenFor(user, username, secret));
    }

    @SuppressWarnings("unchecked")
    private Optional<Object> findUser(String username) {
        if (userManagement == null) {
            return Optional.empty();
        }
        var dataStore = (VortexCrudDataStore<FieldType, Object>) userManagement.dataStoreInstance();
        return dataStore.getRecordsFromTableWhereColumnEquals(userManagement.username().field(), username, 0, 1).stream().findFirst();
    }

    private boolean hasPassword(Object user, String password) {
        Object passwordHash = reflectionService.getValue(user, userManagement.password().field());
        return passwordHash != null && passwordEncoder.matches(password, passwordHash.toString());
    }

    private boolean hasApiKey(Object user, String secret) {
        var apiKeys = userManagement.apiKeys();
        if (apiKeys == null) {
            return false;
        }
        return apiKeys.dataStoreConfig().dataStoreInstance()
                .getRecordsFromTableWhereColumnEquals(apiKeys.hashField(), ApiKey.hash(secret), 0, 1).stream()
                .map(key -> reflectionService.getValue(key, apiKeys.userField()))
                .anyMatch(owner -> isSameUser(user, owner));
    }

    /** Only applies to users who sign in at an external provider. */
    private boolean hasSignedInRecently(Object user) {
        var externalLogin = userManagement.externalLogin();
        if (externalLogin == null || reflectionService.getValue(user, externalLogin.idField()) == null) {
            return true;
        }
        return reflectionService.getValue(user, externalLogin.lastSignInField()) instanceof LocalDateTime lastSignIn
                && lastSignIn.plus(externalLogin.apiAccessDuration()).isAfter(LocalDateTime.now());
    }

    /** The key refers to its owner by id or, with JPA, by entity. */
    private boolean isSameUser(Object user, Object owner) {
        Object ownerId = user.getClass().isInstance(owner) ? reflectionService.getId(owner) : owner;
        return ownerId != null && ownerId.equals(reflectionService.getId(user));
    }

    @SuppressWarnings("unchecked")
    private UsernamePasswordAuthenticationToken tokenFor(Object user, String username, String secret) {
        if (userManagement.isDisabled(reflectionService, user)) {
            throw new DisabledException("User '" + username + "' is disabled");
        }
        var authorities = (List<SimpleGrantedAuthority>) userManagement.resolveRolesForEntity(reflectionService, user);
        return new UsernamePasswordAuthenticationToken(username, secret, authorities);
    }
}
