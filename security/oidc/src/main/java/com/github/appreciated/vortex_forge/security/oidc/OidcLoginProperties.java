package com.github.appreciated.vortex_forge.security.oidc;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param registration  name of the provider in {@code spring.security.oauth2.client.registration}
 * @param rolesClaim    claim with the list of roles, which may be nested, such as {@code realm_access.roles}
 * @param usernameClaim claim with the name for new users
 */
@ConfigurationProperties("vortex-forge.oidc")
record OidcLoginProperties(String registration,
                           @DefaultValue("roles") String rolesClaim,
                           @DefaultValue("preferred_username") String usernameClaim) {
}
