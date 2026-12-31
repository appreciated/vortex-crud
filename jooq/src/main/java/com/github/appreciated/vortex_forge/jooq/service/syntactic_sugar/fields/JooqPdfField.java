package com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.fields;

import com.github.appreciated.vortex_forge.core.config.model.fields.PdfField;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;


public class JooqPdfField {
    public static PdfField.PdfFieldBuilder<TableRecord<?>, TableField<?, ?>, TableImpl<?>> builder() {
        return PdfField.builder();
    }
}
