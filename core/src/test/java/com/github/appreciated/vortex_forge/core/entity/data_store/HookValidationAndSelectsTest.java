package com.github.appreciated.vortex_forge.core.entity.data_store;

import com.github.appreciated.vortex_forge.core.config.model.Selects;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.textfield.TextField;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class HookValidationAndSelectsTest {

    enum SamplePriority {
        LOW, MEDIUM, HIGH
    }

    @Test
    void rejectionsWithAKeyAreTranslatedWhenShown() {
        TextField title = new TextField() {
            @Override
            public String getTranslation(String key, Object... params) {
                return key + " in German for " + params[0];
            }
        };
        HookValidationException rejection = HookValidationException.forFieldKey("title", "title.taken", "Draft");

        rejection.applyToComponents(Map.of("title", title));

        assertEquals("title.taken in German for Draft", title.getErrorMessage());
        assertEquals("title.taken in German for Draft", rejection.getMessage(title));
        assertEquals("Plain text", HookValidationException.of("Plain text").getMessage(title));
    }

    @Test
    void testHookValidationAppliesAndClearsFieldErrors() {
        TextField roomField = new TextField();
        TextField personField = new TextField();
        Map<String, Component> components = Map.of("room", roomField, "person", personField);

        HookValidationException ex = HookValidationException.builder()
                .fieldError("room", "Room is busy")
                .fieldError("person", "Person is busy")
                .build();

        assertEquals(2, ex.getFieldErrors().size());
        assertTrue(ex.getMessage().contains("Room is busy"));
        assertTrue(ex.getMessage().contains("Person is busy"));

        ex.applyToComponents(components);
        assertTrue(roomField.isInvalid());
        assertEquals("Room is busy", roomField.getErrorMessage());
        assertTrue(personField.isInvalid());
        assertEquals("Person is busy", personField.getErrorMessage());

        HookValidationException.clearComponentErrors(components);
        assertFalse(roomField.isInvalid());
        assertTrue(roomField.getErrorMessage() == null || roomField.getErrorMessage().isEmpty());
        assertFalse(personField.isInvalid());
        assertTrue(personField.getErrorMessage() == null || personField.getErrorMessage().isEmpty());
    }

    @Test
    void severalFieldErrorsAreTranslatedWithTheirOwnParameters() {
        var rejection = HookValidationException.builder()
                .fieldErrorKey("room", "room.closed", "09:00")
                .fieldErrorKey("person", "person.absent", "Friday")
                .build()
                .translated((key, parameters) -> key + " for " + parameters[0]);

        assertEquals(Map.of("room", "room.closed for 09:00", "person", "person.absent for Friday"), rejection.getFieldErrors());
        assertEquals("room.closed for 09:00; person.absent for Friday", rejection.getMessage());
    }

    @Test
    void testSelectsFromEnumPreservesOrderAndKeys() {
        LinkedHashMap<SamplePriority, String> map = Selects.fromEnum(SamplePriority.class, "selects.priority");

        assertEquals(List.of(SamplePriority.LOW, SamplePriority.MEDIUM, SamplePriority.HIGH), List.copyOf(map.keySet()));
        assertEquals("selects.priority.low", map.get(SamplePriority.LOW));
        assertEquals("selects.priority.medium", map.get(SamplePriority.MEDIUM));
        assertEquals("selects.priority.high", map.get(SamplePriority.HIGH));
    }
}
