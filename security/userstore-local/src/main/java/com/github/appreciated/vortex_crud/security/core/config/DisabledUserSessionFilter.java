package com.github.appreciated.vortex_crud.security.core.config;

import com.github.appreciated.vortex_crud.security.core.service.LocalStorageUserContextService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.security.autoconfigure.web.servlet.SecurityFilterProperties;
import org.springframework.core.annotation.Order;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Ends the session of a user who was disabled after the sign-in. Checking navigation would not be enough,
 * because the buttons of a page that is already open keep working. Runs before Spring Security, which then treats the request like any other without a session.
 */
@Component
@Order(SecurityFilterProperties.DEFAULT_FILTER_ORDER - 1)
class DisabledUserSessionFilter extends OncePerRequestFilter {

    private static final Logger LOGGER = LoggerFactory.getLogger(DisabledUserSessionFilter.class);

    private final LocalStorageUserContextService<?, ?, ?> userContextService;

    DisabledUserSessionFilter(LocalStorageUserContextService<?, ?, ?> userContextService) {
        this.userContextService = userContextService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain) throws ServletException, IOException {
        var session = request.getSession(false);
        if (session != null
                && session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY) instanceof SecurityContext context
                && userContextService.isDisabled(context.getAuthentication())) {
            LOGGER.info("Ending the session of disabled user '{}'", context.getAuthentication().getName());
            session.invalidate();
        }
        chain.doFilter(request, response);
    }
}
