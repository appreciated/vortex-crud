package com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.fields;

import com.github.appreciated.vortex_forge.core.config.model.fields.BigDecimalField;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;


public class JooqBigDecimalField {
    public static BigDecimalField.BigDecimalFieldBuilder<TableRecord<?>, TableField<?, ?>, TableImpl<?>> builder() {
        return BigDecimalField.builder();
    }
}
