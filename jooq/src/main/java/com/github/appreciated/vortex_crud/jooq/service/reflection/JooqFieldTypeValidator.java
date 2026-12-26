package com.github.appreciated.vortex_crud.jooq.service.reflection;

import com.github.appreciated.vortex_crud.core.entity.reflection.FieldTypeValidator;
import org.jooq.TableField;
import org.springframework.stereotype.Service;

/**
 * jOOQ implementation of FieldTypeValidator that uses jOOQ metadata to determine field types.
 */
@Service
public class JooqFieldTypeValidator implements FieldTypeValidator<TableField<?, ?>> {

    @Override
    public Class<?> getFieldType(Object modelClass, TableField<?, ?> fieldName) {
        if (fieldName == null) {
            return null;
        }

        try {
            // jOOQ TableField provides direct access to the Java type
            return fieldName.getType();
        } catch (Exception e) {
            // Unable to determine field type
        }

        return null;
    }
}
