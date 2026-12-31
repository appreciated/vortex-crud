package com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.fields;

import com.github.appreciated.vortex_forge.core.config.model.fields.MultiSelectValueField;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;


public class JooqMultiSelectValueField {
    public static MultiSelectValueField.MultiSelectValueFieldBuilder<TableRecord<?>, TableField<?, ?>, TableImpl<?>> builder() {
        return MultiSelectValueField.builder();
    }
}
