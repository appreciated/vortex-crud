package com.github.appreciated.vortex_crud.demo.devplatform;

import com.github.appreciated.vortex_crud.security.core.service.ApiKey;
import java.util.Base64;
import com.github.appreciated.vortex_crud.security.core.service.LocalStorageUserContextService;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.jooq.DSLContext;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.InteractiveAuthenticationSuccessEvent;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.CookieManager;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

import static com.github.appreciated.vortex_crud.demo.devplatform.jooq.Tables.USER_API_KEY;
import static com.github.appreciated.vortex_crud.demo.devplatform.jooq.Tables.USERS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Signs in through a minimal identity provider that answers like Keycloak. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("keycloak")
class KeycloakLoginTest {

    private static final String USERNAME = "dev@vortex.local";
    private static HttpServer provider;
    private static RSAKey key;
    private static String issuer;
    private static volatile List<String> roles;
    private static volatile String signedIn;

    @LocalServerPort
    private int port;

    @Autowired
    private DSLContext dsl;

    @DynamicPropertySource
    static void useOwnDatabaseAndProvider(DynamicPropertyRegistry registry) throws Exception {
        Path database = Files.createTempDirectory("keycloak-test").resolve("test.db");
        registry.add("spring.datasource.url", () -> "jdbc:sqlite:" + database);
        key = new RSAKeyGenerator(2048).keyID("test").generate();
        provider = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        issuer = "http://localhost:" + provider.getAddress().getPort();
        provider.createContext("/", KeycloakLoginTest::answer);
        provider.start();
        registry.add("spring.security.oauth2.client.provider.keycloak.issuer-uri", () -> issuer);
    }

    @AfterAll
    static void stopProvider() {
        provider.stop(0);
    }

    @Test
    void createsTheUserOnceAndTakesTheRolesFromEverySignIn() throws Exception {
        roles = List.of("developer", "viewer");
        assertEquals(USERNAME + " [developer, viewer]", signIn());
        roles = List.of("viewer");
        assertEquals(USERNAME + " [viewer]", signIn());

        var users = dsl.selectFrom(USERS).where(USERS.USERNAME.eq(USERNAME)).fetch();
        assertEquals(1, users.size());
        assertEquals("Developer", users.getFirst().getFirstName());
    }

    @Test
    void apiKeysHaveTheRolesOfTheLastSignInUntilItIsTooOldOrTheUserIsDisabled() throws Exception {
        roles = List.of("viewer");
        signIn();
        int userId = dsl.select(USERS.ID).from(USERS).where(USERS.USERNAME.eq(USERNAME)).fetchSingle().value1();
        dsl.insertInto(USER_API_KEY).set(USER_API_KEY.USER_ID, userId).set(USER_API_KEY.TITLE, "Test").set(USER_API_KEY.KEY_HASH, ApiKey.hash("test-key")).execute();
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/rest/repositories"))
                .header("Authorization", "Basic " + Base64.getEncoder().encodeToString((USERNAME + ":test-key").getBytes())).build();

        assertEquals(200, client(HttpClient.Redirect.NEVER).send(request, HttpResponse.BodyHandlers.discarding()).statusCode());
        dsl.update(USERS).set(USERS.DISABLED, true).where(USERS.ID.eq(userId)).execute();
        assertEquals(401, client(HttpClient.Redirect.NEVER).send(request, HttpResponse.BodyHandlers.discarding()).statusCode());
        dsl.update(USERS).set(USERS.DISABLED, false).set(USERS.LAST_SIGN_IN_AT, LocalDateTime.now().minusDays(31)).where(USERS.ID.eq(userId)).execute();
        assertEquals(401, client(HttpClient.Redirect.NEVER).send(request, HttpResponse.BodyHandlers.discarding()).statusCode());
        roles = List.of();
        signIn();
        assertEquals(403, client(HttpClient.Redirect.NEVER).send(request, HttpResponse.BodyHandlers.discarding()).statusCode());
    }

    @Test
    void disabledUsersLoseTheirSessionAndCannotSignInAgain() throws Exception {
        roles = List.of("viewer");
        HttpClient browser = client(HttpClient.Redirect.ALWAYS);
        assertEquals(200, browser.send(request("/"), HttpResponse.BodyHandlers.discarding()).statusCode());
        dsl.update(USERS).set(USERS.DISABLED, true).where(USERS.USERNAME.eq(USERNAME)).execute();
        try {
            assertEquals(403, browser.send(request("/"), HttpResponse.BodyHandlers.discarding()).statusCode());
        } finally {
            dsl.update(USERS).set(USERS.DISABLED, false).where(USERS.USERNAME.eq(USERNAME)).execute();
        }
    }

    @Test
    void aRejectedSignInEndsWithAnError() throws Exception {
        roles = List.of("offline_access");
        assertEquals(403, client(HttpClient.Redirect.ALWAYS).send(request("/"), HttpResponse.BodyHandlers.discarding()).statusCode());
    }

    @Test
    void theLoginPageOfTheFrameworkIsNotReachable() throws Exception {
        for (String path : List.of("/", "/login", "/sign-up")) {
            var response = client(HttpClient.Redirect.NEVER).send(request(path), HttpResponse.BodyHandlers.ofString());
            assertEquals(302, response.statusCode());
            assertTrue(response.headers().firstValue("Location").orElseThrow().endsWith("/oauth2/authorization/keycloak"), path);
        }
    }

    private String signIn() throws Exception {
        signedIn = null;
        client(HttpClient.Redirect.ALWAYS).send(request("/"), HttpResponse.BodyHandlers.discarding());
        return signedIn;
    }

    private HttpClient client(HttpClient.Redirect redirect) {
        return HttpClient.newBuilder().cookieHandler(new CookieManager()).followRedirects(redirect).build();
    }

    private HttpRequest request(String path) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).header("Accept", "text/html").build();
    }

    private static void answer(HttpExchange exchange) throws IOException {
        var parameters = UriComponentsBuilder.fromUri(exchange.getRequestURI()).build(true).getQueryParams();
        Object body = switch (exchange.getRequestURI().getPath()) {
            case "/.well-known/openid-configuration" -> Map.of("issuer", issuer, "authorization_endpoint", issuer + "/auth",
                    "token_endpoint", issuer + "/token", "jwks_uri", issuer + "/certs", "end_session_endpoint", issuer + "/logout",
                    "subject_types_supported", List.of("public"));
            case "/certs" -> new JWKSet(key.toPublicJWK()).toJSONObject();
            case "/auth" -> {
                // The nonce serves as the code, so that the token request can repeat it
                exchange.getResponseHeaders().add("Location", UriComponentsBuilder.fromUriString(decode(parameters.getFirst("redirect_uri")))
                        .build() + "?code=" + parameters.getFirst("nonce") + "&state=" + parameters.getFirst("state"));
                exchange.sendResponseHeaders(302, -1);
                yield null;
            }
            case "/token" -> {
                String form = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                String nonce = decode(UriComponentsBuilder.fromUriString("/?" + form).build().getQueryParams().getFirst("code"));
                yield Map.of("access_token", "access", "token_type", "Bearer", "expires_in", 60, "id_token", idToken(nonce));
            }
            default -> Map.of();
        };
        if (body != null) {
            byte[] json = JsonMapper.shared().writeValueAsBytes(body);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, json.length);
            exchange.getResponseBody().write(json);
        }
        exchange.close();
    }

    private static String idToken(String nonce) {
        try {
            var claims = new JWTClaimsSet.Builder().issuer(issuer).subject("1").audience("dev-platform-demo")
                    .issueTime(new Date()).expirationTime(Date.from(Instant.now().plusSeconds(60)))
                    .claim("nonce", nonce).claim("preferred_username", USERNAME)
                    .claim("given_name", "Developer").claim("family_name", "User")
                    .claim("realm_access", Map.of("roles", roles)).build();
            var token = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("test").build(), claims);
            token.sign(new RSASSASigner(key));
            return token.serialize();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static String decode(String value) {
        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }

    @TestConfiguration
    static class SignInRecorder {

        private final LocalStorageUserContextService<?, ?, ?> users;

        SignInRecorder(LocalStorageUserContextService<?, ?, ?> users) {
            this.users = users;
        }

        @EventListener(InteractiveAuthenticationSuccessEvent.class)
        void record() {
            signedIn = ((org.jooq.Record) users.currentUserEntity()).get(USERS.USERNAME) + " " + new TreeSet<>(users.currentUserRoles());
        }
    }
}
