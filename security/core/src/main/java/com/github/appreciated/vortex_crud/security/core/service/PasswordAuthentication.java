package com.github.appreciated.vortex_crud.security.core.service;

import com.github.appreciated.vortex_crud.core.config.model.IdentityAndAccessManagement;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;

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

    /** Returns an empty result if there is no user management, the user is unknown or the password is wrong. */
    @SuppressWarnings("unchecked")
    public Optional<UsernamePasswordAuthenticationToken> authenticate(String username, String password) {
        if (userManagement == null) {
            return Optional.empty();
        }
        var dataStore = (VortexCrudDataStore<FieldType, Object>) userManagement.dataStoreInstance();
        List<Object> users = dataStore.getRecordsFromTableWhereColumnEquals(userManagement.username().field(), username, 0, 1);
        if (users.isEmpty()) {
            return Optional.empty();
        }
        Object user = users.getFirst();
        Object passwordHash = reflectionService.getValue(user, userManagement.password().field());
        if (passwordHash == null || !passwordEncoder.matches(password, passwordHash.toString())) {
            return Optional.empty();
        }
        var authorities = (List<SimpleGrantedAuthority>) userManagement.resolveRolesForEntity(reflectionService, user);
        return Optional.of(new UsernamePasswordAuthenticationToken(username, password, authorities));
    }
}
