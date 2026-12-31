package com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.fields;

import com.github.appreciated.vortex_forge.core.config.model.fields.TextField;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;

public class JooqTextField extends TextField<TableRecord<?>, TableField<?, ?>, TableImpl<?>> {
    public static TextField.TextFieldBuilder<TableRecord<?>, TableField<?, ?>, TableImpl<?>> builder() {
        return TextField.builder();
    }
}
