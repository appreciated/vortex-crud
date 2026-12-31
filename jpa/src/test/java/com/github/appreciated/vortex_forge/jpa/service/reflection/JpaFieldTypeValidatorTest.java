package com.github.appreciated.vortex_forge.jpa.service.reflection;

import com.github.appreciated.vortex_forge.core.config.model.Field;
import com.github.appreciated.vortex_forge.core.config.model.fields.DateField;
import com.github.appreciated.vortex_forge.core.config.model.fields.IntegerField;
import com.github.appreciated.vortex_forge.core.config.model.fields.TextField;
import com.github.appreciated.vortex_forge.core.entity.reflection.FieldTypeValidator;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Collection;

import static org.junit.jupiter.api.Assertions.*;

class JpaFieldTypeValidatorTest {

    private JpaFieldTypeValidator validator;

    static class BaseEntity {
        private Long inheritedId;
    }

    @Entity
    static class TestEntity extends BaseEntity {
        @Id
        private Integer id;
        private String name;
        private LocalDate birthDate;
        private Integer age;
        private String wrongDateField; // This should fail when paired with DateField

        public String getComputedLabel() {
            return name;
        }
    }

    @BeforeEach
    void setUp() {
        validator = new JpaFieldTypeValidator();
    }

    @Test
    void testGetFieldType_withValidStringField() {
        Class<?> fieldType = validator.getFieldType(TestEntity.class, "name");
        assertEquals(String.class, fieldType);
    }

    @Test
    void testGetFieldType_withValidDateField() {
        Class<?> fieldType = validator.getFieldType(TestEntity.class, "birthDate");
        assertEquals(LocalDate.class, fieldType);
    }

    @Test
    void testGetFieldType_withValidIntegerField() {
        Class<?> fieldType = validator.getFieldType(TestEntity.class, "age");
        assertEquals(Integer.class, fieldType);
    }

    @Test
    void testGetFieldType_withNonExistentField() {
        Class<?> fieldType = validator.getFieldType(TestEntity.class, "nonExistent");
        assertNull(fieldType);
    }

    @Test
    void testGetFieldType_withNullEntity() {
        Class<?> fieldType = validator.getFieldType(null, "name");
        assertNull(fieldType);
    }

    @Test
    void testGetFieldType_withInstance() {
        TestEntity instance = new TestEntity();
        Class<?> fieldType = validator.getFieldType(instance, "name");
        assertEquals(String.class, fieldType);
    }

    @Test
    void testGetExpectedTypes_withTextField() {
        Field<?, String, ?> field = TextField.<Object, String, Object>builder().build();
        Collection<Class<?>> expectedTypes = validator.getExpectedTypes(field);

        assertNotNull(expectedTypes);
        assertTrue(expectedTypes.contains(String.class));
    }

    @Test
    void testGetExpectedTypes_withDateField() {
        Field<?, String, ?> field = DateField.<Object, String, Object>builder().build();
        Collection<Class<?>> expectedTypes = validator.getExpectedTypes(field);

        assertNotNull(expectedTypes);
        assertTrue(expectedTypes.contains(LocalDate.class));
    }

    @Test
    void testGetExpectedTypes_withIntegerField() {
        Field<?, String, ?> field = IntegerField.<Object, String, Object>builder().build();
        Collection<Class<?>> expectedTypes = validator.getExpectedTypes(field);

        assertNotNull(expectedTypes);
        assertTrue(expectedTypes.contains(Integer.class) || expectedTypes.contains(int.class));
    }

    @Test
    void testIsCompatible_stringFieldWithStringType() {
        Field<?, String, ?> field = TextField.<Object, String, Object>builder().build();
        assertTrue(validator.isCompatible(TestEntity.class, "name", field));
    }

    @Test
    void testIsCompatible_dateFieldWithDateType() {
        Field<?, String, ?> field = DateField.<Object, String, Object>builder().build();
        assertTrue(validator.isCompatible(TestEntity.class, "birthDate", field));
    }

    @Test
    void testIsCompatible_integerFieldWithIntegerType() {
        Field<?, String, ?> field = IntegerField.<Object, String, Object>builder().build();
        assertTrue(validator.isCompatible(TestEntity.class, "age", field));
    }

    @Test
    void testIsCompatible_dateFieldWithStringType_shouldFail() {
        Field<?, String, ?> field = DateField.<Object, String, Object>builder().build();
        assertFalse(validator.isCompatible(TestEntity.class, "wrongDateField", field));
    }

    @Test
    void testIsCompatible_textFieldWithDateType_shouldFail() {
        Field<?, String, ?> field = TextField.<Object, String, Object>builder().build();
        assertFalse(validator.isCompatible(TestEntity.class, "birthDate", field));
    }

    @Test
    void testValidateOrThrow_withCompatibleTypes() {
        Field<?, String, ?> field = TextField.<Object, String, Object>builder().build();
        assertDoesNotThrow(() -> validator.validateOrThrow(TestEntity.class, "name", field));
    }

    @Test
    void testValidateOrThrow_withIncompatibleTypes() {
        Field<?, String, ?> field = DateField.<Object, String, Object>builder().build();

        FieldTypeValidator.FieldTypeMismatchException exception = assertThrows(
            FieldTypeValidator.FieldTypeMismatchException.class,
            () -> validator.validateOrThrow(TestEntity.class, "wrongDateField", field)
        );

        assertTrue(exception.getMessage().contains("wrongDateField"));
        assertTrue(exception.getMessage().contains("String"));
        assertTrue(exception.getMessage().contains("DateFieldFactory"));
    }

    @Test
    void testIsPrimitiveCompatible_integerTypes() {
        assertTrue(validator.isPrimitiveCompatible(int.class, Integer.class));
        assertTrue(validator.isPrimitiveCompatible(Integer.class, int.class));
    }

    @Test
    void testIsPrimitiveCompatible_booleanTypes() {
        assertTrue(validator.isPrimitiveCompatible(boolean.class, Boolean.class));
        assertTrue(validator.isPrimitiveCompatible(Boolean.class, boolean.class));
    }

    @Test
    void testIsPrimitiveCompatible_incompatibleTypes() {
        assertFalse(validator.isPrimitiveCompatible(int.class, String.class));
        assertFalse(validator.isPrimitiveCompatible(String.class, Integer.class));
    }

    @Test
    void testGetFieldType_withInheritedField() {
        assertEquals(Long.class, validator.getFieldType(TestEntity.class, "inheritedId"));
    }

    @Test
    void testGetFieldType_withGetterOnlyProperty() {
        assertEquals(String.class, validator.getFieldType(TestEntity.class, "computedLabel"));
    }

    @Test
    void knowsTheFieldsOfAnEntityAndItsRelations() {
        assertTrue(validator.hasField(TestEntity.class, "computedLabel"));
        assertTrue(validator.hasField(TestEntity.class, "name.anything"));
        assertFalse(validator.hasField(TestEntity.class, "nmae"));
    }
}
