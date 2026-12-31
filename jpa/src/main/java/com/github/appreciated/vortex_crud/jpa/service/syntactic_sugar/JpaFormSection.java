package com.github.appreciated.vortex_crud.jpa.service.syntactic_sugar;

import com.github.appreciated.vortex_crud.core.config.model.FormSection;
import com.github.appreciated.vortex_crud.core.config.model.InternalFormElement;

import java.util.List;

/** Syntactic sugar for building a {@link FormSection} in JPA forms. */
public class JpaFormSection {

    public static FormSection.FormSectionBuilder<String> builder() {
        return FormSection.<String>builder();
    }

    public static FormSection.FormSectionBuilder<String> of(
            String title,
            List<InternalFormElement<String>> elements
    ) {
        return FormSection.<String>builder()
                .title(title)
                .elements(elements);
    }
}
