package com.github.appreciated.vortex_forge.core.config.model;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ApplicationRoleTest {

    private enum Role implements ApplicationRole {
        ADMIN, VIEWER
    }

    @Test
    void convertsEnumConstantsToStoredRoleNamesInOrder() {
        assertEquals("viewer", Role.VIEWER.roleName());
        assertEquals(List.of("viewer", "admin"), ApplicationRole.roles(Role.VIEWER, Role.ADMIN));
        assertEquals(List.of(), ApplicationRole.roles());
    }
}
