package com.github.appreciated.vortex_forge.core.config.model;

import com.github.appreciated.vortex_forge.core.annotation.I18nKey;
import com.github.appreciated.vortex_forge.core.annotation.UsesI18nKeys;
import com.github.appreciated.vortex_forge.core.file_provider.VortexResourceProvider;
import com.github.appreciated.vortex_forge.core.ui.actions.RouteAction;
import com.github.appreciated.vortex_forge.core.ui.factories.dialog.VortexDialogFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.item.CardFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.item.VortexItemFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.route.VortexRouteFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.route.kanban.KanbanFactory;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.function.SerializableSupplier;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

import java.util.List;

@Accessors(fluent = true)
@NoArgsConstructor
@Getter
@UsesI18nKeys({"search.caption", "empty.no-items", "kanban.transition-not-allowed"})
public class KanbanRoute<ModelClass, FieldType, RepositoryType> implements RouteRendererSingleChild<ModelClass, FieldType, RepositoryType> {

    @lombok.NonNull
    private DataStoreConfig<ModelClass, FieldType, RepositoryType> dataStoreConfig;

    @I18nKey
    @lombok.NonNull
    private String title;

    private boolean defaultRoute;

    private VortexRouteFactory<ModelClass, FieldType, RepositoryType> factory;

    private VortexDialogFactory<ModelClass, FieldType, RepositoryType> dialogFactory;

    private boolean hiddenInMenu;

    private VortexItemFactory<FieldType> itemFactory;

    @lombok.NonNull
    private FieldType titleField;

    private FieldType descriptionField;

    /** What cards show below the description, such as the priority, the due date or the label of a reference. */
    private List<InternalFormElement<FieldType>> details;

    private FieldType imageField;

    private VortexResourceProvider resourceProvider;

    private FieldType searchField;

    /** Optional parent from the URL. The board only shows its records, and new records belong to it. */
    private String parentRouteName;

    private FieldType parentRouteField;

    @lombok.NonNull
    private FieldType columnField;

    private FieldType rowIndexField;

    private SerializableSupplier<Component> iconFactory;

    private List<String> writeRoles;

    private List<String> readOnlyRoles;

    private FormRouteProvider<ModelClass, FieldType, RepositoryType> form;

    private List<RouteAction<FieldType, ModelClass>> actions;

    private List<RouteFilter<FieldType>> filters;

    private KanbanWorkflow<ModelClass, FieldType, RepositoryType> workflow;

    @Builder
    public KanbanRoute(
            @lombok.NonNull DataStoreConfig<ModelClass, FieldType, RepositoryType> dataStoreConfig,
            @lombok.NonNull String title,
            boolean defaultRoute,
            VortexRouteFactory<ModelClass, FieldType, RepositoryType> factory,
            VortexDialogFactory<ModelClass, FieldType, RepositoryType> dialogFactory,
            boolean hiddenInMenu,
            VortexItemFactory<FieldType> itemFactory,
            @lombok.NonNull FieldType titleField,
            FieldType descriptionField,
            List<InternalFormElement<FieldType>> details,
            FieldType imageField,
            VortexResourceProvider resourceProvider,
            FieldType searchField,
            String parentRouteName,
            FieldType parentRouteField,
            @lombok.NonNull FieldType columnField,
            FieldType rowIndexField,
            SerializableSupplier<Component> iconFactory,
            List<String> writeRoles,
            List<String> readOnlyRoles,
            FormRouteProvider<ModelClass, FieldType, RepositoryType> form,
            List<RouteAction<FieldType, ModelClass>> actions,
            @lombok.Singular List<RouteFilter<FieldType>> filters,
            KanbanWorkflow<ModelClass, FieldType, RepositoryType> workflow
    ) {
        this.dataStoreConfig = dataStoreConfig;
        this.title = title;
        this.defaultRoute = defaultRoute;
        this.factory = factory != null ? factory : new KanbanFactory<>();
        this.dialogFactory = dialogFactory;
        this.hiddenInMenu = hiddenInMenu;
        this.itemFactory = itemFactory != null ? itemFactory : new CardFactory<>();
        this.titleField = titleField;
        this.descriptionField = descriptionField;
        this.details = details != null ? details : List.of();
        this.imageField = imageField;
        this.resourceProvider = resourceProvider;
        this.searchField = searchField;
        if ((parentRouteName == null) != (parentRouteField == null)) {
            throw new IllegalArgumentException("Kanban routes require both parentRouteName and parentRouteField when scoped");
        }
        this.parentRouteName = parentRouteName;
        this.parentRouteField = parentRouteField;
        this.columnField = columnField;
        this.rowIndexField = rowIndexField;
        this.iconFactory = iconFactory;
        this.writeRoles = writeRoles;
        this.readOnlyRoles = readOnlyRoles;
        this.actions = actions;
        this.filters = filters;
        this.workflow = workflow;

        // Inject parent's dataStoreConfig and title into child form
        this.form = form != null ? form.inheritRoles(this) : null;
        if (this.form != null) {
            this.form.dataStoreConfig(this.dataStoreConfig);
            this.form.title(this.title);
        }
    }
}
