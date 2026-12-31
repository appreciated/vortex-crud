package com.github.appreciated.vortex_forge.core.config.model;

import com.github.appreciated.vortex_forge.core.annotation.UsesI18nKeys;
import com.vaadin.flow.function.SerializablePredicate;
import com.github.appreciated.vortex_forge.core.annotation.I18nKey;
import com.github.appreciated.vortex_forge.core.file_provider.VortexResourceProvider;
import com.github.appreciated.vortex_forge.core.ui.actions.RouteAction;
import com.github.appreciated.vortex_forge.core.ui.factories.dialog.FormDialogFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.dialog.VortexDialogFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.item.VortexItemFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.route.VortexRouteFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.route.form.FormRouteFactory;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.function.SerializableSupplier;
import lombok.*;
import lombok.experimental.Accessors;

import java.util.List;
import java.util.Map;

@Accessors(fluent = true)
@NoArgsConstructor
@AllArgsConstructor
@Getter
public class FormRoute<ModelClass, FieldType, RepositoryType> implements
        RouteRendererMultipleChildren<ModelClass, FieldType, RepositoryType>,
        FormRouteProvider<ModelClass, FieldType, RepositoryType> {

    @Setter
    private DataStoreConfig<ModelClass, FieldType, RepositoryType> dataStoreConfig;

    @Setter
    @With
    @I18nKey
    private String title;

    private boolean defaultRoute;

    private VortexRouteFactory<ModelClass, FieldType, RepositoryType> factory = new FormRouteFactory<>();

    private VortexDialogFactory<ModelClass, FieldType, RepositoryType> dialogFactory = new FormDialogFactory<>();

    private boolean hiddenInMenu;

    private boolean isDeleteButtonHidden;

    @With
    private boolean readOnly;

    private VortexItemFactory<FieldType> itemFactory;

    private FieldType titleField;

    private FieldType descriptionField;

    private FieldType imageField;

    private VortexResourceProvider resourceProvider;

    private FieldType searchField;

    @lombok.NonNull
    private List<InternalFormElement<FieldType>> fields;

    @With
    private SerializableSupplier<Component> iconFactory;

    @With
    private List<String> writeRoles;

    @With
    private List<String> readOnlyRoles;

    /** In a dialog, actions with the error theme are in a menu beside the button that closes it. */
    @UsesI18nKeys("button.more-actions")
    private List<RouteAction<FieldType, ModelClass>> actions;

    private Map<String, RouteRenderer<ModelClass, FieldType, RepositoryType>> routes;

    private FormLogic<ModelClass, FieldType, RepositoryType> formLogic;

    private DynamicFieldsConfiguration<ModelClass, FieldType, RepositoryType> dynamicFields;

    /** Records that don't meet this condition are only shown. It doesn't apply to new records. */
    private SerializablePredicate<ModelClass> editableWhen;

    /** Optional i18n key rendered as a subtle help banner above the form. */
    @I18nKey
    private String helpText;

    /** Cross-field, conditional, or uniqueness validators executed before saving. */
    private List<FormValidator<ModelClass, FieldType>> formValidators;

    /** Optional elements rendered in a right-hand contextual column beside the main form on desktop. */
    private List<InternalFormElement<FieldType>> contextFields;

    @Builder
    public FormRoute(
            boolean defaultRoute,
            VortexRouteFactory<ModelClass, FieldType, RepositoryType> factory,
            VortexDialogFactory<ModelClass, FieldType, RepositoryType> dialogFactory,
            boolean hiddenInMenu,
            boolean isDeleteButtonHidden,
            boolean readOnly,
            VortexItemFactory<FieldType> itemFactory,
            FieldType titleField,
            FieldType descriptionField,
            FieldType imageField,
            VortexResourceProvider resourceProvider,
            FieldType searchField,
            @lombok.NonNull List<InternalFormElement<FieldType>> fields,
            SerializableSupplier<Component> iconFactory,
            List<String> writeRoles,
            List<String> readOnlyRoles,
            List<RouteAction<FieldType, ModelClass>> actions,
            Map<String, RouteRenderer<ModelClass, FieldType, RepositoryType>> routes,
            FormLogic<ModelClass, FieldType, RepositoryType> formLogic,
            DynamicFieldsConfiguration<ModelClass, FieldType, RepositoryType> dynamicFields,
            SerializablePredicate<ModelClass> editableWhen,
            String helpText,
            List<FormValidator<ModelClass, FieldType>> formValidators,
            List<InternalFormElement<FieldType>> contextFields
    ) {
        this.defaultRoute = defaultRoute;
        this.factory = factory != null ? factory : new FormRouteFactory<>();
        this.dialogFactory = dialogFactory != null ? dialogFactory : new FormDialogFactory<>();
        this.hiddenInMenu = hiddenInMenu;
        this.isDeleteButtonHidden = isDeleteButtonHidden;
        this.readOnly = readOnly;
        this.itemFactory = itemFactory;
        this.titleField = titleField;
        this.descriptionField = descriptionField;
        this.imageField = imageField;
        this.resourceProvider = resourceProvider;
        this.searchField = searchField;
        this.fields = fields;
        this.iconFactory = iconFactory;
        this.writeRoles = writeRoles;
        this.readOnlyRoles = readOnlyRoles;
        this.actions = actions;
        this.routes = routes;
        this.formLogic = formLogic;
        this.dynamicFields = dynamicFields;
        this.editableWhen = editableWhen;
        this.helpText = helpText;
        this.formValidators = formValidators;
        this.contextFields = contextFields;
    }

    @Override
    public FormRoute<ModelClass, FieldType, RepositoryType> forRecord(ModelClass entity) {
        return editableWhen == null || editableWhen.test(entity) ? this : withReadOnly(true);
    }

    @Override
    public FormRoute<ModelClass, FieldType, RepositoryType> inheritRoles(AccessControlled parent) {
        return withWriteRoles(writeRoles != null ? writeRoles : parent.writeRoles())
                .withReadOnlyRoles(readOnlyRoles != null ? readOnlyRoles : parent.readOnlyRoles())
                .withReadOnly(readOnly || parent.readOnly());
    }
}
