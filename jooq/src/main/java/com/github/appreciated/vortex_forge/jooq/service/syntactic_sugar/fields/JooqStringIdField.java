package com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.fields;

import com.github.appreciated.vortex_forge.core.config.model.fields.StringIdField;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;


public class JooqStringIdField {
    public static StringIdField.StringIdFieldBuilder<TableRecord<?>, TableField<?, ?>, TableImpl<?>> builder() {
        return StringIdField.builder();
    }
}
