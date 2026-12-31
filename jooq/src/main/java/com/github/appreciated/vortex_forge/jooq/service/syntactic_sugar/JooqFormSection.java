package com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar;

import com.github.appreciated.vortex_forge.core.config.model.FormSection;
import com.github.appreciated.vortex_forge.core.config.model.InternalFormElement;
import org.jooq.TableField;

import java.util.List;

/** Syntactic sugar for building a {@link FormSection} in jOOQ forms. */
public class JooqFormSection {

    public static FormSection.FormSectionBuilder<TableField<?, ?>> builder() {
        return FormSection.<TableField<?, ?>>builder();
    }

    public static FormSection.FormSectionBuilder<TableField<?, ?>> of(
            String title,
            List<InternalFormElement<TableField<?, ?>>> elements
    ) {
        return FormSection.<TableField<?, ?>>builder()
                .title(title)
                .elements(elements);
    }
}
