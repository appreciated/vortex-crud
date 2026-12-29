package com.github.appreciated.vortex_crud.security.core.strategy;

import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_crud.security.core.config.VortexCrudRoleProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.GrantedAuthority;

import java.util.*;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FieldBasedRoleResolutionStrategyTest {

    @Mock
    private VortexCrudDataStore<String, Object> userDataStore;
    @Mock
    private VortexCrudDataStore<String, Object> rolesDataStore;
    @Mock
    private ReflectionService<String> reflectionService;

    private FieldBasedRoleResolutionStrategy<String> strategy;
    private final String ROLES_FIELD = "roles";

    @BeforeEach
    void setUp() {
        strategy = new FieldBasedRoleResolutionStrategy<>(ROLES_FIELD);
    }

    @Test
    void resolveRoles_ShouldReturnRoles_WhenUserHasRoles() {
        Object user = new Object();
        Object target = new Object();

        VortexCrudRoleProvider role1 = mock(VortexCrudRoleProvider.class);
        when(role1.getRole()).thenReturn("ROLE_ADMIN");

        VortexCrudRoleProvider role2 = mock(VortexCrudRoleProvider.class);
        when(role2.getRole()).thenReturn("ROLE_USER");

        when(reflectionService.getValue(user, ROLES_FIELD)).thenReturn(Arrays.asList(role1, role2));

        Collection<? extends GrantedAuthority> authorities = strategy.resolveRoles(reflectionService, user, target);

        assertEquals(2, authorities.size());
        assertTrue(authorities.stream().anyMatch(a -> Objects.equals(a.getAuthority(), "ROLE_ADMIN")));
        assertTrue(authorities.stream().anyMatch(a -> Objects.equals(a.getAuthority(), "ROLE_USER")));
    }

    @Test
    void rolesMayBeASet() {
        VortexCrudRoleProvider admin = () -> "admin";
        Object user = new Object();
        when(reflectionService.getValue(user, ROLES_FIELD)).thenReturn(Set.of(admin));

        assertEquals("admin", strategy.resolveRoles(reflectionService, user, null).iterator().next().getAuthority());
    }

    @Test
    void resolveRoles_ShouldReturnEmpty_WhenUserHasNoRoles() {
        Object user = new Object();
        Object target = new Object();

        when(reflectionService.getValue(user, ROLES_FIELD)).thenReturn(Collections.emptyList());

        Collection<? extends GrantedAuthority> authorities = strategy.resolveRoles(reflectionService, user, target);

        assertTrue(authorities.isEmpty());
    }

    @Test
    void resolveRoles_ShouldReturnEmpty_WhenRolesFieldIsNull() {
        Object user = new Object();
        Object target = new Object();

        when(reflectionService.getValue(user, ROLES_FIELD)).thenReturn(null);

        Collection<? extends GrantedAuthority> authorities = strategy.resolveRoles(reflectionService, user, target);

        assertTrue(authorities.isEmpty());
    }

    @Test
    void resolveRoles_ShouldReturnEmpty_WhenValueIsNotACollection() {
        Object user = new Object();
        Object target = new Object();

        when(reflectionService.getValue(user, ROLES_FIELD)).thenReturn("NotACollection");

        Collection<? extends GrantedAuthority> authorities = strategy.resolveRoles(reflectionService, user, target);

        assertTrue(authorities.isEmpty());
    }

    @Test
    void resolveRoles_ShouldReturnEmpty_WhenUserIsNull() {
        Object target = new Object();
        Collection<? extends GrantedAuthority> authorities = strategy.resolveRoles(reflectionService, null, target);
        assertTrue(authorities.isEmpty());
    }

    @Test
    void insertUserWithRole_ShouldNotSaveUser_WhenStoreReturnsAnotherRole() {
        Object user = new Object();
        Object admin = new Object();
        when(rolesDataStore.getRecordsFromTableWhereColumnEquals("name", "viewer", 0, 1)).thenReturn(List.of(admin));
        when(reflectionService.getValue(admin, "name")).thenReturn("admin");
        var withRoles = new FieldBasedRoleResolutionStrategy<>(ROLES_FIELD, rolesDataStore, "name");

        assertThrows(IllegalStateException.class,
                () -> withRoles.insertUserWithRole(reflectionService, userDataStore, user, "viewer"));
        verifyNoInteractions(userDataStore);
    }
}
