package com.github.appreciated.vortex_crud.security.core.service;

import org.springframework.security.authentication.DisabledException;
import com.github.appreciated.vortex_crud.core.config.model.IdentityAndAccessManagement;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

/** Checks credentials against the user datastore for the login view. */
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
                .map(user -> tokenFor(userManagement, reflectionService, user, username, password));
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

    @SuppressWarnings("unchecked")
    static <FieldType> UsernamePasswordAuthenticationToken tokenFor(IdentityAndAccessManagement<?, FieldType, ?> userManagement,
                                                                    ReflectionService<FieldType> reflectionService,
                                                                    Object user, String username, String secret) {
        if (userManagement.isDisabled(reflectionService, user)) {
            throw new DisabledException("User '" + username + "' is disabled");
        }
        var authorities = (List<SimpleGrantedAuthority>) userManagement.resolveRolesForEntity(reflectionService, user);
        return new UsernamePasswordAuthenticationToken(username, secret, authorities);
    }
}
