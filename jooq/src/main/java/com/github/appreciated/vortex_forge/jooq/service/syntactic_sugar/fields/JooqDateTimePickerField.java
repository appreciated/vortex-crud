package com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.fields;

import com.github.appreciated.vortex_forge.core.config.model.fields.DateTimePickerField;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;


public class JooqDateTimePickerField {
    public static DateTimePickerField.DateTimePickerFieldBuilder<TableRecord<?>, TableField<?, ?>, TableImpl<?>> builder() {
        return DateTimePickerField.builder();
    }
}
