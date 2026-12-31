package com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar;

import com.github.appreciated.vortex_forge.core.config.model.FormSection;
import com.github.appreciated.vortex_forge.core.config.model.InternalFormElement;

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
