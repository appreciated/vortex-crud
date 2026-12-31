package com.github.appreciated.vortex_forge.security.oidc;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

import java.util.Collection;

/** Has the name of the local user, which can differ from the current name at the provider. */
class LocalOidcUser extends DefaultOidcUser {

    private final String username;

    LocalOidcUser(String username, Collection<? extends GrantedAuthority> roles, OidcUser externalUser) {
        super(roles, externalUser.getIdToken(), externalUser.getUserInfo());
        this.username = username;
    }

    @Override
    public String getName() {
        return username;
    }
}
