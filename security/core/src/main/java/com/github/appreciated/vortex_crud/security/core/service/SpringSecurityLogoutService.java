package com.github.appreciated.vortex_crud.security.core.service;

import com.github.appreciated.vortex_crud.core.security.VortexCrudLogoutService;
import com.vaadin.flow.spring.security.AuthenticationContext;
import org.springframework.stereotype.Service;

@Service
public class SpringSecurityLogoutService implements VortexCrudLogoutService {

    private final AuthenticationContext authenticationContext;

    public SpringSecurityLogoutService(AuthenticationContext authenticationContext) {
        this.authenticationContext = authenticationContext;
    }

    @Override
    public void logout() {
        authenticationContext.logout();
    }
}
