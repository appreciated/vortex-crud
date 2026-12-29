package com.github.appreciated.vortex_crud.core.security;

import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CurrentUserTest {

    @Test
    void hasTheIdOfTheSignedInUserAndNoneOtherwise() {
        ObjectProvider<VortexCrudRbacPermissionChecker<?, ?, ?>> checkers = mock();
        VortexCrudRbacPermissionChecker<?, ?, ?> checker = mock();
        ReflectionService<String> reflectionService = mock();
        when(reflectionService.getId("Max")).thenReturn(7);
        CurrentUser currentUser = new CurrentUser(checkers, reflectionService);

        assertNull(currentUser.id());
        when(checkers.getIfAvailable()).thenReturn((VortexCrudRbacPermissionChecker) checker);
        assertNull(currentUser.id());
        when(checker.currentUserEntity()).thenReturn("Max");
        assertEquals(7, currentUser.<Integer>id());
    }
}
