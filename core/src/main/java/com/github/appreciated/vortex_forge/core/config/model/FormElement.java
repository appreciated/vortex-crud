package com.github.appreciated.vortex_forge.core.config.model;

import com.github.appreciated.vortex_forge.core.annotation.I18nKey;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.collection.VortexCollectionFactory;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.experimental.Accessors;
import lombok.experimental.SuperBuilder;

import java.util.List;


@Accessors(fluent = true)
@AllArgsConstructor
@SuperBuilder
@Getter
public class FormElement<ModelClass, FieldType, RepositoryType> implements ValidatableConfiguration, InternalFormElement<FieldType> {

    @lombok.NonNull
    private FieldType field;

    private VortexCollectionFactory<ModelClass, FieldType, RepositoryType> factory;

    private boolean readOnly;

    private List<String> readOnlyForRoles;

    @I18nKey
    @lombok.NonNull
    private String label;

    @I18nKey
    private String helperText;

    private int span;

    private boolean avatar;

    private boolean avatarOnly;

    private FieldType avatarImageField;

    private com.github.appreciated.vortex_forge.core.file_provider.VortexResourceProvider avatarResourceProvider;
}