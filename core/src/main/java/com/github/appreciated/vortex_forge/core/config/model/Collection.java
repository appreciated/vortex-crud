package com.github.appreciated.vortex_forge.core.config.model;

import com.github.appreciated.vortex_forge.core.ui.factories.dialog.ConnectDialogFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.dialog.FormDialogFactory;
import com.github.appreciated.vortex_forge.core.annotation.I18nKey;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.ui.factories.dialog.VortexDialogFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.collection.VortexCollectionFactory;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

import java.util.List;

@Accessors(fluent = true)
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Getter
public class Collection<ModelClass, FieldType, RepositoryType> implements InternalFormElement<FieldType>, CollectionConfiguration<ModelClass, FieldType, RepositoryType> {

    @lombok.NonNull
    private FieldType field;

    private boolean readOnly;

    private List<String> readOnlyForRoles;

    @I18nKey
    @lombok.NonNull
    private String label;

    private int span;

    private VortexCollectionFactory<ModelClass, FieldType, RepositoryType> listFactory;

    /**
     * Opens and adds records. By default a dialog with the form, or one that chooses the connected record of a
     * {@link #manyToMany}. Without a form, the records of a {@link #oneToMany} are only shown.
     */
    private VortexDialogFactory<ModelClass, FieldType, RepositoryType> dialogFactory;

    @I18nKey
    private String emptyMessage;

    private FormRouteProvider<ModelClass, FieldType, RepositoryType> form;

    private FieldType titleField;

    @lombok.NonNull
    private DataStoreConfig<ModelClass, FieldType, RepositoryType> dataStoreConfig;

    private OneToMany<ModelClass, FieldType, RepositoryType> oneToMany;

    private ManyToMany<ModelClass, FieldType, RepositoryType> manyToMany;

    private List<FieldType> children;

    /**
     * Custom builder that injects the dataStoreConfig into the child form after building.
     */
    public static class CollectionBuilder<ModelClass, FieldType, RepositoryType> {
        public Collection<ModelClass, FieldType, RepositoryType> build() {
            if (dialogFactory == null && manyToMany != null) {
                dialogFactory = new ConnectDialogFactory<>();
            } else if (dialogFactory == null && form != null) {
                dialogFactory = new FormDialogFactory<>();
            }
            Collection<ModelClass, FieldType, RepositoryType> instance = new Collection<>(
                    this.field, this.readOnly, this.readOnlyForRoles, this.label, this.span,
                    this.listFactory, this.dialogFactory, this.emptyMessage, this.form, this.titleField,
                    this.dataStoreConfig, this.oneToMany, this.manyToMany, this.children
            );

            // Inject collection's dataStoreConfig into child form
            if (instance.form != null) {
                instance.form.dataStoreConfig(instance.dataStoreConfig);
                if (instance.form.title() == null) {
                    instance.form.title(instance.emptyMessage);
                }
            }

            return instance;
        }
    }

    @Override
    public VortexDataStore<FieldType, ModelClass> dataStoreInstance() {
        return dataStoreConfig.dataStoreInstance();
    }
}
