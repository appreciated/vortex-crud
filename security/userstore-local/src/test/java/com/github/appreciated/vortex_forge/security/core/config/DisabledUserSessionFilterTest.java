package com.github.appreciated.vortex_forge.security.core.config;

import com.github.appreciated.vortex_forge.security.core.service.LocalStorageUserContextService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class DisabledUserSessionFilterTest {
    private static final String IMAGE = "/VAADIN/dynamic/resource/1/image.png";

    private final LocalStorageUserContextService<?, ?, ?> users = mock(LocalStorageUserContextService.class);
    private final DisabledUserSessionFilter filter = new DisabledUserSessionFilter(users);
    private final MockHttpSession session = new MockHttpSession();

    @BeforeEach
    void signIn() {
        session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
                new SecurityContextImpl(new TestingAuthenticationToken("max", "")));
    }

    @Test
    void theImagesOfAPageShareOneCheck() throws Exception {
        for (int image = 0; image < 100; image++) {
            request("GET", IMAGE);
        }

        verify(users).isDisabled(any());
    }

    @ParameterizedTest
    @CsvSource({"GET, /projects", "POST, /", "POST, /VAADIN/dynamic/upload"})
    void aDisabledUserCannotDoAnythingEvenRightAfterACheck(String method, String uri) throws Exception {
        request("GET", "/");
        when(users.isDisabled(any())).thenReturn(true);

        request("GET", IMAGE);
        assertFalse(session.isInvalid());
        request(method, uri);
        assertTrue(session.isInvalid());
    }

    private void request(String method, String uri) throws Exception {
        var request = new MockHttpServletRequest(method, uri);
        request.setSession(session);
        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());
    }
}
