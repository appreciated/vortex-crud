package com.github.appreciated.vortex_forge.security.core.config;

import java.time.Instant;
import java.time.Duration;
import org.springframework.http.HttpMethod;
import jakarta.servlet.http.HttpSession;
import com.github.appreciated.vortex_forge.security.core.service.LocalStorageUserContextService;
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
 * because the buttons of a page that is already open keep working. A page loads its images and scripts with many
 * requests, so these share one check for a few seconds. Opening pages and using them is always checked. Runs before Spring Security, which then treats the request like any other without a session.
 */
@Component
@Order(SecurityFilterProperties.DEFAULT_FILTER_ORDER - 1)
class DisabledUserSessionFilter extends OncePerRequestFilter {

    private static final Logger LOGGER = LoggerFactory.getLogger(DisabledUserSessionFilter.class);

    private static final String CHECKED_AT = DisabledUserSessionFilter.class.getName() + ".checkedAt";
    private static final Duration CHECK_INTERVAL = Duration.ofSeconds(5);

    private final LocalStorageUserContextService<?, ?, ?> userContextService;

    DisabledUserSessionFilter(LocalStorageUserContextService<?, ?, ?> userContextService) {
        this.userContextService = userContextService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain) throws ServletException, IOException {
        var session = request.getSession(false);
        if (session != null
                && session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY) instanceof SecurityContext context
                && !wasJustChecked(request, session)) {
            if (userContextService.isDisabled(context.getAuthentication())) {
                LOGGER.info("Ending the session of disabled user '{}'", context.getAuthentication().getName());
                session.invalidate();
            } else {
                session.setAttribute(CHECKED_AT, Instant.now());
            }
        }
        chain.doFilter(request, response);
    }

    private static boolean wasJustChecked(HttpServletRequest request, HttpSession session) {
        return HttpMethod.GET.matches(request.getMethod())
                && request.getRequestURI().startsWith(request.getContextPath() + "/VAADIN/")
                && session.getAttribute(CHECKED_AT) instanceof Instant checkedAt
                && checkedAt.plus(CHECK_INTERVAL).isAfter(Instant.now());
    }
}
