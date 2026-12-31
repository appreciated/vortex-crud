package com.github.appreciated.vortex_forge.jpa.service.reflection;

import com.github.appreciated.vortex_forge.core.config.model.Field;
import com.github.appreciated.vortex_forge.core.config.model.fields.DateField;
import com.github.appreciated.vortex_forge.core.config.model.fields.TextField;
import com.github.appreciated.vortex_forge.core.entity.reflection.FieldTypeValidator;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration test demonstrating how field type validation prevents ClassCastException
 * errors during binding. This test simulates the real-world scenario where a developer
 * accidentally configures a DateField for a String property, which would cause a
 * ClassCastException at runtime when Vaadin's DatePicker tries to setValue with a String.
 */
class FieldTypeMismatchIntegrationTest {

    private JpaFieldTypeValidator validator;

    @Entity
    static class Milestone {
        @Id
        private Integer id;

        private String name;

        // Correctly typed date field
        private LocalDate dueDate;

        // WRONG: This should be LocalDate but is String
        // This simulates the error from the user's issue
        private String wronglyTypedDueDate;
    }

    @BeforeEach
    void setUp() {
        validator = new JpaFieldTypeValidator();
    }

    @Test
    void demonstrateCorrectConfiguration() {
        // Correct: LocalDate field with DateField UI component
        Field<?, String, ?> dateField = DateField.<Object, String, Object>builder().build();

        // This should pass validation
        assertDoesNotThrow(() ->
            validator.validateOrThrow(Milestone.class, "dueDate", dateField)
        );

        assertTrue(validator.isCompatible(Milestone.class, "dueDate", dateField));
    }

    @Test
    void demonstrateIncorrectConfiguration_WouldCauseClassCastException() {
        // WRONG: String field with DateField UI component
        // This is the configuration error that caused the user's ClassCastException
        Field<?, String, ?> dateField = DateField.<Object, String, Object>builder().build();

        // This should fail validation BEFORE navigation, preventing the ClassCastException
        FieldTypeValidator.FieldTypeMismatchException exception = assertThrows(
            FieldTypeValidator.FieldTypeMismatchException.class,
            () -> validator.validateOrThrow(Milestone.class, "wronglyTypedDueDate", dateField)
        );

        // Verify the error message is helpful for debugging
        String errorMessage = exception.getMessage();
        assertTrue(errorMessage.contains("wronglyTypedDueDate"),
            "Error should mention the field name");
        assertTrue(errorMessage.contains("String"),
            "Error should mention the actual type");
        assertTrue(errorMessage.contains("DateFieldFactory"),
            "Error should mention the factory");
        assertTrue(errorMessage.contains("LocalDate"),
            "Error should mention expected type");

        System.out.println("Error message that would be shown to developer:");
        System.out.println(errorMessage);
    }

    @Test
    void demonstrateStringFieldConfiguration() {
        // Correct: String field with TextField UI component
        Field<?, String, ?> textField = TextField.<Object, String, Object>builder().build();

        // Both string fields should work with TextField
        assertDoesNotThrow(() ->
            validator.validateOrThrow(Milestone.class, "name", textField)
        );
        assertDoesNotThrow(() ->
            validator.validateOrThrow(Milestone.class, "wronglyTypedDueDate", textField)
        );
    }

    @Test
    void demonstrateWhatWouldHappenWithoutValidation() {
        /*
         * Without this validation, the following sequence would occur:
         *
         * 1. Developer configures DateField for a String property
         * 2. Application starts successfully (no compile-time error)
         * 3. User navigates to the form
         * 4. FormCreator creates DatePicker component
         * 5. DataBinder binds the component to the entity
         * 6. Binder.setBean() is called
         * 7. DatePicker.setValue(String) is called
         * 8. ClassCastException: String cannot be cast to LocalDate
         * 9. User sees InternalServerError page
         *
         * With our validation:
         * 1. Developer configures DateField for a String property
         * 2. Application starts successfully
         * 3. User navigates to the form
         * 4. FormCreator validates field types BEFORE creating components
         * 5. Clear FieldTypeMismatchException is thrown with helpful message
         * 6. Developer can quickly identify and fix the configuration error
         */

        Field<?, String, ?> dateField = DateField.<Object, String, Object>builder().build();

        // The validation catches the error early with a clear message
        FieldTypeValidator.FieldTypeMismatchException exception = assertThrows(
            FieldTypeValidator.FieldTypeMismatchException.class,
            () -> validator.validateOrThrow(Milestone.class, "wronglyTypedDueDate", dateField)
        );

        // Instead of a confusing ClassCastException deep in Vaadin code
        assertNotNull(exception.getMessage());
        assertTrue(exception.getMessage().contains("Field type mismatch"));
    }
}
