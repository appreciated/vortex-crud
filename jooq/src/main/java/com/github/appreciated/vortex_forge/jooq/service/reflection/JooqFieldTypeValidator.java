package com.github.appreciated.vortex_forge.jooq.service.reflection;

import org.jooq.TableRecord;
import com.github.appreciated.vortex_forge.core.entity.reflection.FieldTypeValidator;
import org.jooq.TableField;
import org.springframework.stereotype.Service;

/**
 * jOOQ implementation of FieldTypeValidator that uses jOOQ metadata to determine field types.
 */
@Service
public class JooqFieldTypeValidator implements FieldTypeValidator<TableField<?, ?>> {

    @Override
    public String nameOf(TableField<?, ?> field) {
        return field.getName();
    }

    @Override
    public Class<?> getFieldType(Object modelClass, TableField<?, ?> fieldName) {
        return fieldName != null ? fieldName.getType() : null;
    }

    @Override
    public boolean hasField(Class<?> modelClass, TableField<?, ?> fieldName) {
        return fieldName.getTable() == null || !TableRecord.class.isAssignableFrom(modelClass)
                || modelClass.isAssignableFrom(fieldName.getTable().getRecordType());
    }
}
