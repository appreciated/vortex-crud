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

    /** The form has no input for the field, for example because actions change it, but its history shows the changes. */
    private boolean onlyInHistory;

    /** Creates a missing record from the input of a reference. Set it with the datastore of the referenced records. */
    private FormRoute<ModelClass, FieldType, RepositoryType> createForm;

    public abstract static class FormElementBuilder<ModelClass, FieldType, RepositoryType,
            C extends FormElement<ModelClass, FieldType, RepositoryType>,
            B extends FormElementBuilder<ModelClass, FieldType, RepositoryType, C, B>> {

        /**
         * Lets users create a missing record from the input of a reference: with the button beside it, or by typing a
         * name that doesn't exist yet. Only offered to users who may write with this form.
         */
        public B createForm(DataStoreConfig<ModelClass, FieldType, RepositoryType> dataStoreConfig,
                            FormRoute<ModelClass, FieldType, RepositoryType> form) {
            form.dataStoreConfig(dataStoreConfig);
            this.createForm = form;
            return self();
        }
    }
}
