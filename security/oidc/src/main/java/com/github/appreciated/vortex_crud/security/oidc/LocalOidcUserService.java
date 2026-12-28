package com.github.appreciated.vortex_crud.security.oidc;

import com.github.appreciated.vortex_crud.core.config.model.ExternalLogin;
import com.github.appreciated.vortex_crud.core.config.model.IdentityAndAccessManagement;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/** Finds the local user of a sign-in by the ID at the provider and creates it if necessary. */
class LocalOidcUserService<ModelClass, FieldType, RepositoryType> implements OAuth2UserService<OidcUserRequest, OidcUser> {

    private final OidcUserService provider = new OidcUserService();
    private final IdentityAndAccessManagement<ModelClass, FieldType, RepositoryType> userManagement;
    private final ExternalLogin<FieldType> externalLogin;
    private final VortexCrudDataStore<FieldType, ModelClass> users;
    private final ReflectionService<FieldType> reflectionService;
    private final OidcLoginProperties properties;

    LocalOidcUserService(IdentityAndAccessManagement<ModelClass, FieldType, RepositoryType> userManagement,
                         ReflectionService<FieldType> reflectionService, OidcLoginProperties properties) {
        this.userManagement = userManagement;
        this.externalLogin = userManagement.externalLogin();
        this.users = userManagement.dataStoreInstance();
        this.reflectionService = reflectionService;
        this.properties = properties;
    }

    @Override
    public OidcUser loadUser(OidcUserRequest request) {
        return toLocalUser(provider.loadUser(request));
    }

    OidcUser toLocalUser(OidcUser externalUser) {
        List<String> roles = roles(externalUser.getClaims());
        ModelClass user = findUser(externalLogin.idField(), externalUser.getSubject());
        if (user == null && !roles.isEmpty()) {
            user = createUser(externalUser, roles);
        } else if (user != null) {
            // Also if the sign-in gets rejected, because the API keys of the user keep working
            recordSignIn(user, roles);
            users.updateRecordById(user);
        }
        if (user != null && userManagement.isDisabled(reflectionService, user)) {
            throw rejected("User '" + externalUser.getSubject() + "' is disabled");
        }
        if (user == null || userManagement.resolveRolesForEntity(reflectionService, user).isEmpty()) {
            throw rejected("User '" + externalUser.getSubject() + "' has no role of this application in the claim '" + properties.rolesClaim() + "'");
        }
        String username = reflectionService.getString(user, userManagement.username().field());
        return new LocalOidcUser(username, roles.stream().map(SimpleGrantedAuthority::new).toList(), externalUser);
    }

    private ModelClass createUser(OidcUser externalUser, List<String> roles) {
        FieldType usernameField = userManagement.username().field();
        String username = externalUser.getClaimAsString(properties.usernameClaim());
        if (username == null || username.isBlank()) {
            throw rejected("User '" + externalUser.getSubject() + "' has no claim '" + properties.usernameClaim() + "'");
        }
        // Linking by name would hand the account to whoever gets that name at the provider
        if (findUser(usernameField, username) != null) {
            throw rejected("The username of '" + externalUser.getSubject() + "' belongs to another local user");
        }
        ModelClass user = users.newInstance();
        reflectionService.setValue(user, externalLogin.idField(), externalUser.getSubject());
        reflectionService.setValue(user, usernameField, username);
        recordSignIn(user, roles);
        externalLogin.userFields().forEach((field, claim) -> reflectionService.setValue(user, field, externalUser.getClaimAsString(claim)));
        users.insertRecord(user);
        return user;
    }

    private void recordSignIn(ModelClass user, List<String> roles) {
        reflectionService.setValue(user, externalLogin.rolesField(), String.join(",", roles));
        reflectionService.setValue(user, externalLogin.lastSignInField(), LocalDateTime.now());
    }

    private ModelClass findUser(FieldType field, String value) {
        return users.getRecordsFromTableWhereColumnEquals(field, value, 0, 1).stream().findFirst().orElse(null);
    }

    /** Providers also list roles that other applications use. */
    private List<String> roles(Map<String, Object> claims) {
        List<String> available = userManagement.availableRoles() == null ? null : userManagement.availableRoles().roles();
        return claim(claims, properties.rolesClaim()) instanceof Collection<?> roles
                ? roles.stream().map(String::valueOf).filter(role -> available == null || available.contains(role)).distinct().toList()
                : List.of();
    }

    /** Names can contain dots themselves, such as {@code https://example.com/roles}. */
    private Object claim(Map<?, ?> claims, String path) {
        if (claims.containsKey(path)) {
            return claims.get(path);
        }
        int dot = path.indexOf('.');
        return dot > 0 && claims.get(path.substring(0, dot)) instanceof Map<?, ?> nested ? claim(nested, path.substring(dot + 1)) : null;
    }

    private OAuth2AuthenticationException rejected(String reason) {
        return new OAuth2AuthenticationException(new OAuth2Error("access_denied"), reason);
    }
}
