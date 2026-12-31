package com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.fields;

import com.github.appreciated.vortex_forge.core.config.model.fields.SwitchField;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;

public class JooqSwitchField {
    public static SwitchField.SwitchFieldBuilder<TableRecord<?>, TableField<?, ?>, TableImpl<?>> builder() {
        return SwitchField.builder();
    }
}
