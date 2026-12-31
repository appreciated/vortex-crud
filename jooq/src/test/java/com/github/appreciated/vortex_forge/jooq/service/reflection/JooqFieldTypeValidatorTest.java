package com.github.appreciated.vortex_forge.jooq.service.reflection;

import com.github.appreciated.vortex_forge.jooq.models.tables.records.TestTableRecord;
import com.github.appreciated.vortex_forge.jooq.models.tables.records.CalendarEventsRecord;
import com.github.appreciated.vortex_forge.core.config.model.Field;
import com.github.appreciated.vortex_forge.core.config.model.fields.DateField;
import com.github.appreciated.vortex_forge.core.config.model.fields.IntegerField;
import com.github.appreciated.vortex_forge.core.config.model.fields.TextField;
import com.github.appreciated.vortex_forge.core.entity.reflection.FieldTypeValidator;
import org.jooq.TableField;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;
import org.jooq.impl.TableImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Collection;

import static com.github.appreciated.vortex_forge.jooq.models.tables.CalendarEvents.CALENDAR_EVENTS;
import static org.junit.jupiter.api.Assertions.*;

class JooqFieldTypeValidatorTest {

    private JooqFieldTypeValidator validator;

    // Mock jOOQ table for testing
    static class TestTable extends TableImpl<org.jooq.Record> {
        public static final TestTable TEST_TABLE = new TestTable();

        public final TableField<org.jooq.Record, Integer> ID =
            createField(DSL.name("id"), SQLDataType.INTEGER, this, "");

        public final TableField<org.jooq.Record, String> NAME =
            createField(DSL.name("name"), SQLDataType.VARCHAR, this, "");

        public final TableField<org.jooq.Record, LocalDate> BIRTH_DATE =
            createField(DSL.name("birth_date"), SQLDataType.LOCALDATE, this, "");

        public final TableField<org.jooq.Record, Integer> AGE =
            createField(DSL.name("age"), SQLDataType.INTEGER, this, "");

        public final TableField<org.jooq.Record, String> WRONG_DATE_FIELD =
            createField(DSL.name("wrong_date_field"), SQLDataType.VARCHAR, this, "");

        private TestTable() {
            super(DSL.name("test_table"));
        }
    }

    @BeforeEach
    void setUp() {
        validator = new JooqFieldTypeValidator();
    }

    @Test
    void testGetFieldType_withValidStringField() {
        Class<?> fieldType = validator.getFieldType(null, TestTable.TEST_TABLE.NAME);
        assertEquals(String.class, fieldType);
    }

    @Test
    void testGetFieldType_withValidDateField() {
        Class<?> fieldType = validator.getFieldType(null, TestTable.TEST_TABLE.BIRTH_DATE);
        assertEquals(LocalDate.class, fieldType);
    }

    @Test
    void testGetFieldType_withValidIntegerField() {
        Class<?> fieldType = validator.getFieldType(null, TestTable.TEST_TABLE.AGE);
        assertEquals(Integer.class, fieldType);
    }

    @Test
    void testGetFieldType_withNullField() {
        Class<?> fieldType = validator.getFieldType(null, null);
        assertNull(fieldType);
    }

    @Test
    void testGetExpectedTypes_withTextField() {
        Field<?, TableField<?, ?>, ?> field = TextField.<Object, TableField<?, ?>, Object>builder().build();
        Collection<Class<?>> expectedTypes = validator.getExpectedTypes(field);

        assertNotNull(expectedTypes);
        assertTrue(expectedTypes.contains(String.class));
    }

    @Test
    void testGetExpectedTypes_withDateField() {
        Field<?, TableField<?, ?>, ?> field = DateField.<Object, TableField<?, ?>, Object>builder().build();
        Collection<Class<?>> expectedTypes = validator.getExpectedTypes(field);

        assertNotNull(expectedTypes);
        assertTrue(expectedTypes.contains(LocalDate.class));
    }

    @Test
    void testGetExpectedTypes_withIntegerField() {
        Field<?, TableField<?, ?>, ?> field = IntegerField.<Object, TableField<?, ?>, Object>builder().build();
        Collection<Class<?>> expectedTypes = validator.getExpectedTypes(field);

        assertNotNull(expectedTypes);
        assertTrue(expectedTypes.contains(Integer.class) || expectedTypes.contains(int.class));
    }

    @Test
    void testIsCompatible_stringFieldWithStringType() {
        Field<?, TableField<?, ?>, ?> field = TextField.<Object, TableField<?, ?>, Object>builder().build();
        assertTrue(validator.isCompatible(null, TestTable.TEST_TABLE.NAME, field));
    }

    @Test
    void testIsCompatible_dateFieldWithDateType() {
        Field<?, TableField<?, ?>, ?> field = DateField.<Object, TableField<?, ?>, Object>builder().build();
        assertTrue(validator.isCompatible(null, TestTable.TEST_TABLE.BIRTH_DATE, field));
    }

    @Test
    void testIsCompatible_integerFieldWithIntegerType() {
        Field<?, TableField<?, ?>, ?> field = IntegerField.<Object, TableField<?, ?>, Object>builder().build();
        assertTrue(validator.isCompatible(null, TestTable.TEST_TABLE.AGE, field));
    }

    @Test
    void testIsCompatible_dateFieldWithStringType_shouldFail() {
        Field<?, TableField<?, ?>, ?> field = DateField.<Object, TableField<?, ?>, Object>builder().build();
        assertFalse(validator.isCompatible(null, TestTable.TEST_TABLE.WRONG_DATE_FIELD, field));
    }

    @Test
    void testIsCompatible_textFieldWithDateType_shouldFail() {
        Field<?, TableField<?, ?>, ?> field = TextField.<Object, TableField<?, ?>, Object>builder().build();
        assertFalse(validator.isCompatible(null, TestTable.TEST_TABLE.BIRTH_DATE, field));
    }

    @Test
    void testValidateOrThrow_withCompatibleTypes() {
        Field<?, TableField<?, ?>, ?> field = TextField.<Object, TableField<?, ?>, Object>builder().build();
        assertDoesNotThrow(() -> validator.validateOrThrow(null, TestTable.TEST_TABLE.NAME, field));
    }

    @Test
    void testValidateOrThrow_withIncompatibleTypes() {
        Field<?, TableField<?, ?>, ?> field = DateField.<Object, TableField<?, ?>, Object>builder().build();

        FieldTypeValidator.FieldTypeMismatchException exception = assertThrows(
            FieldTypeValidator.FieldTypeMismatchException.class,
            () -> validator.validateOrThrow(null, TestTable.TEST_TABLE.WRONG_DATE_FIELD, field)
        );

        assertTrue(exception.getMessage().contains("wrong_date_field"));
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
    void fieldsOfOtherTablesAreNotPartOfARecord() {
        assertTrue(validator.hasField(CalendarEventsRecord.class, CALENDAR_EVENTS.ID));
        assertTrue(validator.hasField(CalendarEventsRecord.class, CALENDAR_EVENTS.as("event").ID));
        assertFalse(validator.hasField(TestTableRecord.class, CALENDAR_EVENTS.ID));
    }
}
