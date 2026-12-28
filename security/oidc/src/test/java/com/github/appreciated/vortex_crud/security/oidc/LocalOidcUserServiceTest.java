package com.github.appreciated.vortex_crud.security.oidc;

import java.util.stream.Stream;
import com.github.appreciated.vortex_crud.core.config.model.ExternalLogin;
import com.github.appreciated.vortex_crud.core.config.model.IdentityAndAccessManagement;
import com.github.appreciated.vortex_crud.core.config.model.Roles;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@SuppressWarnings("unchecked")
class LocalOidcUserServiceTest {

    private final List<Map<String, Object>> table = new ArrayList<>();
    private final IdentityAndAccessManagement<Map<String, Object>, String, Object> userManagement = mock(IdentityAndAccessManagement.class, RETURNS_DEEP_STUBS);
    private final ReflectionService<String> reflectionService = mock();

    @BeforeEach
    void setUp() {
        VortexCrudDataStore<String, Map<String, Object>> users = mock();
        when(users.newInstance()).thenAnswer(call -> new HashMap<>());
        when(users.insertRecord(any())).thenAnswer(call -> {
            table.add(call.getArgument(0));
            return call.getArgument(0);
        });
        when(users.getRecordsFromTableWhereColumnEquals(any(), any(), anyInt(), anyInt())).thenAnswer(call ->
                table.stream().filter(user -> call.getArgument(1).equals(user.get(call.<String>getArgument(0)))).toList());
        when(reflectionService.getString(any(), any())).thenAnswer(call -> call.<Map<String, String>>getArgument(0).get(call.<String>getArgument(1)));
        doAnswer(call -> call.<Map<String, Object>>getArgument(0).put(call.getArgument(1), call.getArgument(2)))
                .when(reflectionService).setValue(any(), any(), any());
        when(userManagement.dataStoreInstance()).thenReturn(users);
        when(userManagement.username().field()).thenReturn("username");
        when(userManagement.externalLogin()).thenReturn(new ExternalLogin<>("externalId", "roles", "lastSignIn", Duration.ofDays(30), Map.of("firstName", "given_name")));
        when(userManagement.availableRoles()).thenReturn(Roles.builder().roles(List.of("admin", "viewer")).build());
        doAnswer(call -> Stream.of(call.<Map<String, String>>getArgument(1).get("roles").split(",")).filter(role -> !role.isEmpty()).toList())
                .when(userManagement).resolveRolesForEntity(any(), any());
    }

    @Test
    void createsTheUserAtTheFirstSignIn() {
        OidcUser user = signIn("roles", "42", "erika", Map.of("roles", List.of("viewer", "offline_access")));

        assertInstanceOf(LocalDateTime.class, table.getFirst().remove("lastSignIn"));
        assertEquals(List.of(Map.of("externalId", "42", "username", "erika", "roles", "viewer", "firstName", "Erika")), table);
        assertEquals("erika", user.getName());
        assertEquals(List.of("viewer"), roles(user));
    }

    @Test
    void keepsTheAccountIfTheNameChangesAtTheProvider() {
        signIn("roles", "42", "erika", Map.of("roles", List.of("viewer")));

        assertEquals("erika", signIn("roles", "42", "erika.new", Map.of("roles", List.of("viewer"))).getName());
        assertEquals(1, table.size());
    }

    @Test
    void neverSignsInToTheAccountOfSomebodyElse() {
        table.add(new HashMap<>(Map.of("username", "max")));

        assertThrows(OAuth2AuthenticationException.class, () -> signIn("roles", "666", "max", Map.of("roles", List.of("viewer"))));
    }

    @Test
    void rejectsUsersWithoutARoleOfTheApplication() {
        assertThrows(OAuth2AuthenticationException.class, () -> signIn("roles", "42", "erika", Map.of("roles", List.of("offline_access"))));
        assertThrows(OAuth2AuthenticationException.class, () -> signIn("roles", "42", "erika", Map.of()));
        assertEquals(List.of(), table);
    }

    @Test
    void losesTheStoredRolesWithTheRejectedSignIn() {
        signIn("roles", "42", "erika", Map.of("roles", List.of("viewer")));

        assertThrows(OAuth2AuthenticationException.class, () -> signIn("roles", "42", "erika", Map.of()));
        assertEquals("", table.getFirst().get("roles"));
    }

    @Test
    void findsRolesInNestedClaimsAndInNamesWithDots() {
        assertEquals(List.of("admin"), roles(signIn("realm_access.roles", "1", "a", Map.of("realm_access", Map.of("roles", List.of("admin"))))));
        assertEquals(List.of("admin"), roles(signIn("https://example.com/roles", "2", "b", Map.of("https://example.com/roles", List.of("admin")))));
    }

    private OidcUser signIn(String rolesClaim, String subject, String username, Map<String, Object> roleClaims) {
        Map<String, Object> claims = new HashMap<>(roleClaims);
        claims.putAll(Map.of("sub", subject, "preferred_username", username, "given_name", "Erika"));
        var token = new OidcIdToken("token", Instant.now(), Instant.now().plusSeconds(60), claims);
        return new LocalOidcUserService<>(userManagement, reflectionService, new OidcLoginProperties("provider", rolesClaim, "preferred_username"))
                .toLocalUser(new DefaultOidcUser(List.of(), token));
    }

    private List<String> roles(OidcUser user) {
        return user.getAuthorities().stream().map(GrantedAuthority::getAuthority).toList();
    }
}
