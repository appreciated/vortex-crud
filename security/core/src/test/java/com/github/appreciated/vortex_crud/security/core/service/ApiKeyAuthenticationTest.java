package com.github.appreciated.vortex_crud.security.core.service;

import com.github.appreciated.vortex_crud.core.config.model.ApiKeys;
import com.github.appreciated.vortex_crud.core.config.model.ExternalLogin;
import com.github.appreciated.vortex_crud.core.config.model.IdentityAndAccessManagement;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@SuppressWarnings("unchecked")
class ApiKeyAuthenticationTest {

    private record User(int id) {
    }

    private record Key(Object owner) {
    }

    private final IdentityAndAccessManagement<Object, String, Object> userManagement = mock(IdentityAndAccessManagement.class, RETURNS_DEEP_STUBS);
    private final ReflectionService<String> reflectionService = mock(ReflectionService.class);
    private final VortexCrudDataStore<String, Object> keys = mock(VortexCrudDataStore.class);
    private final ApiKeyAuthentication<Object, String, Object> authentication =
            new ApiKeyAuthentication<>(userManagement, reflectionService);

    @BeforeEach
    void setUp() {
        VortexCrudDataStore<String, Object> users = mock(VortexCrudDataStore.class);
        when(users.getRecordById(1)).thenReturn(new User(1));
        when(userManagement.username().field()).thenReturn("username");
        when(userManagement.dataStoreInstance()).thenReturn(users);
        ApiKeys<Object, String, Object> apiKeys = mock(ApiKeys.class, RETURNS_DEEP_STUBS);
        when(apiKeys.dataStoreConfig().dataStoreInstance()).thenReturn(keys);
        when(apiKeys.hashField()).thenReturn("hash");
        when(apiKeys.userField()).thenReturn("owner");
        when(userManagement.apiKeys()).thenReturn(apiKeys);
        when(userManagement.externalLogin()).thenReturn(null);
        doReturn(List.of()).when(userManagement).resolveRolesForEntity(any(), any());
        when(reflectionService.getValue(any(Key.class), any())).thenAnswer(call -> ((Key) call.getArgument(0)).owner());
        when(reflectionService.getString(any(User.class), eq("username"))).thenReturn("max");
    }

    @Test
    void aKeySignsInItsOwner() {
        assertTrue(acceptsKeyOf(1));
        assertEquals("max", authentication.authenticate("secret").orElseThrow().getName());
        assertFalse(acceptsKeyOf(2), "The owner was deleted");
        assertFalse(authentication.authenticate("other").isPresent());
    }

    @Test
    void usersOfAnExternalProviderNeedARecentSignIn() {
        when(userManagement.externalLogin()).thenReturn(new ExternalLogin<>("externalId", "roles", "lastSignIn", Duration.ofDays(30), Map.of()));
        assertTrue(acceptsKeyOf(1), "Local users don't sign in at the provider");

        when(reflectionService.getValue(any(User.class), eq("externalId"))).thenReturn("42");
        assertFalse(acceptsKeyOf(1), "No sign-in is known");
        when(reflectionService.getValue(any(User.class), eq("lastSignIn"))).thenReturn(LocalDateTime.now().minusDays(29));
        assertTrue(acceptsKeyOf(1));
        when(reflectionService.getValue(any(User.class), eq("lastSignIn"))).thenReturn(LocalDateTime.now().minusDays(31));
        assertFalse(acceptsKeyOf(1));
    }

    private boolean acceptsKeyOf(Object owner) {
        when(keys.getRecordsFromTableWhereColumnEquals("hash", ApiKey.hash("secret"), 0, 1)).thenReturn(List.of(new Key(owner)));
        return authentication.authenticate("secret").isPresent();
    }
}
