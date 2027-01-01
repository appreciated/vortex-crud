package com.github.appreciated.vortex_forge.security.core.service;

import com.github.appreciated.vortex_forge.core.config.model.IdentityAndAccessManagement;
import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.time.LocalDateTime;
import java.util.Optional;

/** Finds the user of an API client by the key it sends. */
public class ApiKeyAuthentication<ModelClass, FieldType, RepositoryType> {

    private final IdentityAndAccessManagement<ModelClass, FieldType, RepositoryType> userManagement;
    private final ReflectionService<FieldType> reflectionService;

    public ApiKeyAuthentication(IdentityAndAccessManagement<ModelClass, FieldType, RepositoryType> userManagement,
                                ReflectionService<FieldType> reflectionService) {
        this.userManagement = userManagement;
        this.reflectionService = reflectionService;
    }

    /**
     * Returns an empty result if the key is unknown or its owner has to sign in at the external provider again.
     *
     * @throws org.springframework.security.authentication.DisabledException if the owner is disabled
     */
    public Optional<UsernamePasswordAuthenticationToken> authenticate(String key) {
        var apiKeys = userManagement == null ? null : userManagement.apiKeys();
        if (apiKeys == null) {
            return Optional.empty();
        }
        return apiKeys.dataStoreConfig().dataStoreInstance()
                .getRecordsFromTableWhereColumnEquals(apiKeys.hashField(), ApiKey.hash(key), 0, 1).stream().findFirst()
                .flatMap(record -> signIn(reflectionService.getValue(record, apiKeys.userField()),
                        reflectionService.getString(record, apiKeys.titleField())));
    }

    private Optional<UsernamePasswordAuthenticationToken> signIn(Object userId, String title) {
        return Optional.ofNullable(userId)
                .map(id -> (Object) userManagement.dataStoreInstance().getRecordById(id))
                .filter(this::hasSignedInRecently)
                .map(user -> {
                    var token = PasswordAuthentication.tokenFor(userManagement, reflectionService, user,
                            reflectionService.getString(user, userManagement.username().field()), null);
                    token.setDetails(new ApiKeyDetails(title));
                    return token;
                });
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
}
