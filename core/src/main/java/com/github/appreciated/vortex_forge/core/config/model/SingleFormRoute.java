package com.github.appreciated.vortex_forge.core.config.model;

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
import lombok.experimental.SuperBuilder;

import java.util.List;

/**
 * Configuration for a form route that edits a specific single entry based on configuration, rather than using an ID
 * from the URL path.
 * ...
 */
@Accessors(fluent = true)
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Builder
public class SingleFormRoute<ModelClass, FieldType, RepositoryType> implements FormRouteProvider<ModelClass, FieldType, RepositoryType> {

    @Setter
    private DataStoreConfig<ModelClass, FieldType, RepositoryType> dataStoreConfig;

    @Setter
    @I18nKey
    private String title;

    private boolean defaultRoute;

    @Builder.Default
    private VortexRouteFactory<ModelClass, FieldType, RepositoryType> factory = new FormRouteFactory<>();

    @Builder.Default
    private VortexDialogFactory<ModelClass, FieldType, RepositoryType> dialogFactory = new FormDialogFactory<>();

    private boolean hiddenInMenu;

    private final boolean isDeleteButtonHidden = true;

    private boolean readOnly;

    private VortexItemFactory<FieldType> itemFactory;

    /** Field shown in the heading. Without it, the heading is the title of the route. */
    private FieldType titleField;

    private FieldType descriptionField;

    private FieldType imageField;

    private VortexResourceProvider resourceProvider;

    private FieldType searchField;

    private SerializableSupplier<Component> iconFactory;

    private List<String> writeRoles;

    private List<String> readOnlyRoles;

    private FieldType entityFilterField;

    /**
     * Provider that supplies the filter value dynamically (e.g., from security context).
     */
    private SerializableSupplier<Object> entityFilterValueProvider;

    public FieldType entityFilterField() {
        return entityFilterField;
    }

    public SerializableSupplier<Object> entityFilterValueProvider() {
        return entityFilterValueProvider;
    }

    private List<RouteAction<FieldType, ModelClass>> actions;

    @lombok.NonNull
    private List<InternalFormElement<FieldType>> fields;
}
