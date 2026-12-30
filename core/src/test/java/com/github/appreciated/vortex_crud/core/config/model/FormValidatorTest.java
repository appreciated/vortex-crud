package com.github.appreciated.vortex_crud.core.config.model;

import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.testsupport.MapReflectionService;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class FormValidatorTest {

    private final MapReflectionService reflection = new MapReflectionService();

    @Test
    void afterOrEqualAllowsEqualAfterOrMissingDatesAndRejectsEarlier() {
        FormValidator<Map<String, Object>, String> validator = FormValidator.afterOrEqual("end", "start", "err.date.order");

        assertDoesNotThrow(() -> validator.validate(Map.of("start", LocalDate.of(2026, 3, 1), "end", LocalDate.of(2026, 3, 5)), reflection));
        assertDoesNotThrow(() -> validator.validate(Map.of("start", LocalDate.of(2026, 3, 1), "end", LocalDate.of(2026, 3, 1)), reflection));
        assertDoesNotThrow(() -> validator.validate(Map.of("start", LocalDate.of(2026, 3, 1)), reflection));
        assertDoesNotThrow(() -> validator.validate(Map.of("end", LocalDate.of(2026, 3, 1)), reflection));

        HookValidationException ex = assertThrows(HookValidationException.class,
                () -> validator.validate(Map.of("start", LocalDate.of(2026, 3, 5), "end", LocalDate.of(2026, 3, 1)), reflection));
        assertEquals("err.date.order", ex.getFieldErrors().get("end"));
        assertEquals("err.date.order", ex.getMessage());
    }

    @Test
    void requiredWhenPredicateEnforcesOnlyWhenConditionHolds() {
        FormValidator<Map<String, Object>, String> validator = FormValidator.requiredWhen(
                "reason", e -> Boolean.TRUE.equals(e.get("rejected")), "err.reason.required");

        assertDoesNotThrow(() -> validator.validate(Map.of("rejected", false), reflection));
        assertDoesNotThrow(() -> validator.validate(Map.of("rejected", true, "reason", "Out of budget"), reflection));

        HookValidationException onNull = assertThrows(HookValidationException.class,
                () -> validator.validate(Map.of("rejected", true), reflection));
        assertEquals("err.reason.required", onNull.getFieldErrors().get("reason"));
        assertEquals("err.reason.required", onNull.getMessage());

        HookValidationException onBlank = assertThrows(HookValidationException.class,
                () -> validator.validate(Map.of("rejected", true, "reason", "   "), reflection));
        assertEquals("err.reason.required", onBlank.getFieldErrors().get("reason"));
    }

    @Test
    void requiredWhenFieldEqualsEnforcesOnlyWhenFieldMatches() {
        FormValidator<Map<String, Object>, String> validator = FormValidator.requiredWhen(
                "status", "CLOSED", "resolution", "err.resolution.required");

        assertDoesNotThrow(() -> validator.validate(Map.of("status", "OPEN"), reflection));
        assertDoesNotThrow(() -> validator.validate(Map.of("status", "CLOSED", "resolution", "Fixed"), reflection));

        HookValidationException onNull = assertThrows(HookValidationException.class,
                () -> validator.validate(Map.of("status", "CLOSED"), reflection));
        assertEquals("err.resolution.required", onNull.getFieldErrors().get("resolution"));
        assertEquals("err.resolution.required", onNull.getMessage());

        HookValidationException onBlank = assertThrows(HookValidationException.class,
                () -> validator.validate(Map.of("status", "CLOSED", "resolution", " "), reflection));
        assertEquals("err.resolution.required", onBlank.getFieldErrors().get("resolution"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void uniqueSkipsBlankAllowsSelfUpdateAndRejectsDuplicate() {
        VortexCrudDataStore<String, Map<String, Object>> store = mock(VortexCrudDataStore.class);
        FormValidator<Map<String, Object>, String> validator = FormValidator.unique(store, "email", "err.email.unique");

        // Null / blank skips datastore query
        assertDoesNotThrow(() -> validator.validate(new HashMap<>(), reflection));
        assertDoesNotThrow(() -> validator.validate(Map.of("email", "   "), reflection));
        verifyNoInteractions(store);

        // Self update (same id) is allowed
        Map<String, Object> self = Map.of("id", 1, "email", "a@example.com");
        when(store.getRecordsFromTableWhereColumnEquals("email", "a@example.com", 0, 2)).thenReturn(List.of(self));
        assertDoesNotThrow(() -> validator.validate(self, reflection));

        // Another record with different id is rejected
        Map<String, Object> newcomer = Map.of("id", 2, "email", "a@example.com");
        HookValidationException ex = assertThrows(HookValidationException.class,
                () -> validator.validate(newcomer, reflection));
        assertEquals("err.email.unique", ex.getFieldErrors().get("email"));
        assertEquals("err.email.unique", ex.getMessage());
    }
}
