package com.github.appreciated.vortex_forge.core.config.model;

import com.github.appreciated.vortex_forge.core.annotation.I18nKey;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NonNull;
import lombok.experimental.Accessors;

import java.util.List;

/**
 * Groups related form elements under a titled (and optionally collapsible) section in a {@link FormRoute}.
 * Child elements bind to the same entity and are visible to {@link FormLogic} and {@code ReferenceField.dependsOn}
 * just like top-level elements.
 */
@Accessors(fluent = true)
@AllArgsConstructor
@Builder
@Getter
public class FormSection<FieldType> implements InternalFormElement<FieldType> {

    @I18nKey
    @NonNull
    private String title;

    @I18nKey
    private String description;

    @NonNull
    private List<InternalFormElement<FieldType>> elements;

    private boolean collapsible;

    @Builder.Default
    private boolean opened = true;

    @Builder.Default
    private int span = 2;

    @Override
    public FieldType field() {
        return null;
    }

    @Override
    public boolean readOnly() {
        return false;
    }

    @Override
    public List<String> readOnlyForRoles() {
        return null;
    }

    @Override
    public String label() {
        return title;
    }
}
