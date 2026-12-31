package com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.fields;

import com.github.appreciated.vortex_forge.core.config.model.fields.FileField;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;


public class JooqFileField {
    public static FileField.FileFieldBuilder<TableRecord<?>, TableField<?, ?>, TableImpl<?>> builder() {
        return FileField.builder();
    }
}
