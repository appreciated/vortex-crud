package com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.fields;

import com.github.appreciated.vortex_forge.core.config.model.fields.VideoField;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;


public class JooqVideoField {
    public static VideoField.VideoFieldBuilder<TableRecord<?>, TableField<?, ?>, TableImpl<?>> builder() {
        return VideoField.builder();
    }
}
