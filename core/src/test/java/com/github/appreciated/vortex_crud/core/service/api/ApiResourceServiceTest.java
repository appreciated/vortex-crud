package com.github.appreciated.vortex_crud.core.service.api;

import com.github.appreciated.vortex_crud.core.config.model.FieldValidator;
import com.github.appreciated.vortex_crud.core.config.model.*;
import com.github.appreciated.vortex_crud.core.config.model.fields.PasswordField;
import com.github.appreciated.vortex_crud.core.config.model.fields.TextField;
import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudTransactions;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_crud.core.security.VortexCrudRbacPermissionChecker;
import com.github.appreciated.vortex_crud.core.security.VortexCrudRbacPermissionChecker.FieldAccessLevel;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.transaction.PlatformTransactionManager;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@SuppressWarnings("unchecked")
class ApiResourceServiceTest {

    private final VortexCrudContext<Object, String, Object> context = mock(VortexCrudContext.class, RETURNS_DEEP_STUBS);
    private final VortexCrudDataStore<String, Object> store = mock(VortexCrudDataStore.class);
    private final VortexCrudRbacPermissionChecker<Object, String, Object> checker = mock(VortexCrudRbacPermissionChecker.class);
    private final PlatformTransactionManager transactionManager = mock(PlatformTransactionManager.class);
    private final Map<String, Object> stored = new HashMap<>(Map.of("key", "1", "title", "Old", "secret", "hidden"));

    @BeforeEach
    void setUp() {
        ReflectionService<String> reflection = mock(ReflectionService.class);
        when(reflection.getValue(any(), any())).thenAnswer(call -> ((Map<?, ?>) call.getArgument(0)).get(call.getArgument(1)));
        doAnswer(call -> ((Map<Object, Object>) call.getArgument(0)).put(call.getArgument(1), call.getArgument(2)))
                .when(reflection).setValue(any(), any(), any());
        when(context.reflectionService()).thenReturn(reflection);
        when(context.fieldNameResolver().getKeyForFieldType(any())).thenAnswer(call -> call.getArgument(0));
        when(context.fieldTypeValidator()).thenReturn(null);
        when(context.rbacPermissionChecker()).thenReturn(checker);
        when(checker.hasUserReadAccessToRoute(any())).thenReturn(true);
        when(checker.getUserFieldAccess(any(), any())).thenReturn(FieldAccessLevel.WRITE);
        when(context.canWrite(any())).thenReturn(true);
        when(context.canWrite(any(), any())).thenReturn(true);
        when(context.translationService().getTranslation(eq("task.locked"), any(), any(Object[].class))).thenReturn("The task is locked");

        when(store.getIdField()).thenReturn("key");
        when(store.getModelClass()).thenReturn(Object.class);
        when(store.parseId(any())).thenAnswer(call -> call.getArgument(0));
        when(store.copyForUpdate(any())).thenAnswer(call -> call.getArgument(0));
        when(store.getRecordsFromTableWhereFiltersEqual(any(), anyInt(), anyInt())).thenReturn(List.of(stored));
    }

    @Test
    void appliesRecordFiltersToEveryAccess() {
        var service = service(new StaticRouteFilter<>("owner", "max"), "title");

        service.list("tasks", Map.of(), 0, 10);
        service.get("tasks", "1");
        service.update("tasks", "1", Map.of("title", "New"));

        verify(store, atLeast(4)).getRecordsFromTableWhereFiltersEqual(
                argThat(filters -> filters.stream().anyMatch(filter -> filter.field().equals("owner") && filter.value().equals("max"))), anyInt(), anyInt());
        verify(store, never()).getRecordById(any());
    }

    @Test
    void offersNothingIfARecordFilterHasNoValue() {
        var service = service(DynamicRouteFilter.<String>builder().field("owner").valueProvider(() -> null).build(), "title");

        assertEquals(0, service.list("tasks", Map.of(), 0, 10).total());
        assertCode(ApiResourceException.Code.NOT_FOUND, () -> service.get("tasks", "1"));
        verify(store, never()).getRecordsFromTableWhereFiltersEqual(any(), anyInt(), anyInt());
    }

    @Test
    void rollsBackChangesThatLeaveTheRecordFilters() {
        when(store.getRecordsFromTableWhereFiltersEqual(any(), anyInt(), anyInt())).thenReturn(List.of(stored), List.of());

        assertCode(ApiResourceException.Code.FORBIDDEN, () -> service(null, "title").update("tasks", "1", Map.of("title", "New")));
        verify(transactionManager).rollback(any());
        verify(transactionManager, never()).commit(any());
    }

    @Test
    void hidesFieldsWithoutAccess() {
        when(checker.getUserFieldAccess(any(), any())).thenReturn(FieldAccessLevel.READ_ONLY, FieldAccessLevel.NONE);
        var service = service(null, "title", "secret");

        assertEquals(Set.of("id", "title"), service.get("tasks", "1").keySet());
        when(checker.getUserFieldAccess(any(), any())).thenReturn(FieldAccessLevel.READ_ONLY, FieldAccessLevel.NONE);
        assertEquals(Map.of("secret", "is unknown"), assertThrows(ApiResourceException.class,
                () -> service.list("tasks", Map.of("secret", "hidden"), 0, 10)).fieldErrors());
        when(checker.getUserFieldAccess(any(), any())).thenReturn(FieldAccessLevel.READ_ONLY, FieldAccessLevel.NONE);
        assertEquals(Map.of("title", "is read-only", "secret", "is unknown"), assertThrows(ApiResourceException.class,
                () -> service.update("tasks", "1", Map.of("title", "x", "secret", "x"))).fieldErrors());
    }

    @Test
    void reportsHookRejectionsByPublicNameAndTranslated() {
        doThrow(HookValidationException.forFieldKey("title", "task.locked")).when(store).updateRecordById(any());

        var rejection = assertThrows(ApiResourceException.class, () -> service(null, "title").update("tasks", "1", Map.of("title", "New")));
        assertEquals("The task is locked", rejection.getMessage());
        assertEquals(Map.of("title", "The task is locked"), rejection.fieldErrors());
    }

    @Test
    void resourcesNeedUserManagementAndRoleChecks() {
        when(context.rbacPermissionChecker()).thenReturn(null);
        assertThrows(IllegalStateException.class, () -> service(null, "title"));

        when(context.rbacPermissionChecker()).thenReturn(checker);
        when(context.configService().configuration().identityAndAccessManagement()).thenReturn(null);
        assertThrows(IllegalStateException.class, () -> service(null, "title"));
    }

    private static class Task {
        @jakarta.validation.constraints.NotBlank
        private String title;
    }

    @Test
    void annotatedPropertiesAreRequired() {
        when(store.getModelClass()).thenReturn((Class) Task.class);

        assertEquals(Map.of("title", "is required"), assertThrows(ApiResourceException.class,
                () -> service(null, "title").create("tasks", Map.of())).fieldErrors());
    }

    @Test
    void translatesTheMessagesOfValidators() {
        when(context.translationService().getTranslation(eq("validation.max-length"), any(), eq(5))).thenReturn("At most 5 characters");

        assertEquals(Map.of("title", "At most 5 characters"), assertThrows(ApiResourceException.class,
                () -> service(null, "title").update("tasks", "1", Map.of("title", "Too long"))).fieldErrors());
    }

    @Test
    void passwordsCannotBePublished() {
        assertTrue(assertThrows(IllegalStateException.class, () -> service(null, "password")).getMessage().contains("password"));
    }

    private void assertCode(ApiResourceException.Code code, org.junit.jupiter.api.function.Executable call) {
        assertEquals(code, assertThrows(ApiResourceException.class, call).code());
    }

    private ApiResourceService<Object, String, Object> service(RouteFilter<String> filter, String... fields) {
        var dataStore = DataStoreConfig.<Object, String, Object>builder()
                .dataStoreInstance(store)
                .fields(Map.of("title", TextField.<Object, String, Object>builder().validators(List.of(FieldValidator.maxLength(5))).build(),
                        "secret", TextField.<Object, String, Object>builder().build(),
                        "password", PasswordField.<Object, String, Object>builder().build()))
                .build();
        var resource = ApiResource.<Object, String, Object>builder()
                .dataStoreConfig(dataStore)
                .fields(java.util.Arrays.stream(fields).map(ApiResourceField::of).toList())
                .operations(EnumSet.allOf(ApiOperation.class))
                .filters(filter == null ? List.of() : List.of(filter))
                .build();
        when(context.configService().configuration().apiResources()).thenReturn(Map.of("tasks", resource));
        when(context.configService().configuration().apiVersions()).thenReturn(ApiVersions.startingWith("1"));
        ObjectProvider<PlatformTransactionManager> managers = mock(ObjectProvider.class);
        when(managers.getIfUnique()).thenReturn(transactionManager);
        return new ApiResourceService<>(context, new VortexCrudTransactions(managers));
    }
}
