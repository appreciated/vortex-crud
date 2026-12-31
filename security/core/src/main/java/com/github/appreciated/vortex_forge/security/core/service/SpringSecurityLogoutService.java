package com.github.appreciated.vortex_forge.security.core.service;

import com.github.appreciated.vortex_forge.core.security.VortexLogoutService;
import com.vaadin.flow.spring.security.AuthenticationContext;
import org.springframework.stereotype.Service;

@Service
public class SpringSecurityLogoutService implements VortexLogoutService {

    private final AuthenticationContext authenticationContext;

    public SpringSecurityLogoutService(AuthenticationContext authenticationContext) {
        this.authenticationContext = authenticationContext;
    }

    @Override
    public void logout() {
        authenticationContext.logout();
    }
}
