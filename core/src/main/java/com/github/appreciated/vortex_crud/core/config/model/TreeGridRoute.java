package com.github.appreciated.vortex_crud.core.config.model;

import com.github.appreciated.vortex_crud.core.annotation.I18nKey;
import com.github.appreciated.vortex_crud.core.annotation.UsesI18nKeys;
import com.github.appreciated.vortex_crud.core.file_provider.VortexCrudResourceProvider;
import com.github.appreciated.vortex_crud.core.ui.actions.RouteAction;
import com.github.appreciated.vortex_crud.core.ui.factories.dialog.VortexCrudDialogFactory;
import com.github.appreciated.vortex_crud.core.ui.factories.item.CardFactory;
import com.github.appreciated.vortex_crud.core.ui.factories.item.VortexCrudItemFactory;
import com.github.appreciated.vortex_crud.core.ui.factories.route.VortexCrudRouteFactory;
import com.github.appreciated.vortex_crud.core.ui.factories.route.tree_grid.TreeGridRouteFactory;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.function.SerializableSupplier;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

import java.util.List;

/**
 * Declarative hierarchical {@code TreeGrid} route configuration for self-referencing entities
 * (e.g., Tasks &amp; Subtasks, Work Breakdown Structures, Category trees, Organization hierarchies).
 * <p>
 * The first entry in {@link #columns} is rendered as the expandable hierarchy column; any remaining
 * entries are rendered as standard columns. Each row includes a quick-add child button when a
 * {@link #form} is configured, pre-filling {@link #parentField} via
 * {@link com.github.appreciated.vortex_crud.core.ui.factories.dialog.FormDialogPayload}.
 */
@Accessors(fluent = true)
@NoArgsConstructor
@Getter
public class TreeGridRoute<ModelClass, FieldType, RepositoryType>
        implements RouteRendererSingleChild<ModelClass, FieldType, RepositoryType>, AccessControlled {

    @lombok.NonNull
    private DataStoreConfig<ModelClass, FieldType, RepositoryType> dataStoreConfig;

    @I18nKey
    @lombok.NonNull
    private String title;

    /**
     * Self-referencing foreign-key field pointing to the parent entity's ID (null for root rows).
     */
    @lombok.NonNull
    private FieldType parentField;

    private boolean defaultRoute;

    private VortexCrudRouteFactory<ModelClass, FieldType, RepositoryType> factory;

    private VortexCrudDialogFactory<ModelClass, FieldType, RepositoryType> dialogFactory;

    private boolean hiddenInMenu;

    private VortexCrudItemFactory<FieldType> itemFactory;

    private VortexCrudResourceProvider resourceProvider;

    private boolean inlineEdit;

    @UsesI18nKeys("search.caption")
    private FieldType searchField;

    private SerializableSupplier<Component> iconFactory;

    private List<String> writeRoles;

    private List<String> readOnlyRoles;

    private FormRouteProvider<ModelClass, FieldType, RepositoryType> form;

    @lombok.NonNull
    private List<InternalFormElement<FieldType>> columns;

    private List<RouteAction<FieldType, ModelClass>> actions;

    private List<RouteFilter<FieldType>> filters;

    /**
     * Optional parent route segment name (e.g. {@code "projects"}) for scoping the tree to a parent route entity.
     */
    private String parentRouteName;

    /**
     * Optional foreign-key field on tree entities referencing the active parent route entity.
     */
    private FieldType parentRouteField;

    @Builder
    public TreeGridRoute(
            @lombok.NonNull DataStoreConfig<ModelClass, FieldType, RepositoryType> dataStoreConfig,
            @lombok.NonNull String title,
            @lombok.NonNull FieldType parentField,
            boolean defaultRoute,
            VortexCrudRouteFactory<ModelClass, FieldType, RepositoryType> factory,
            VortexCrudDialogFactory<ModelClass, FieldType, RepositoryType> dialogFactory,
            boolean hiddenInMenu,
            VortexCrudItemFactory<FieldType> itemFactory,
            VortexCrudResourceProvider resourceProvider,
            boolean inlineEdit,
            FieldType searchField,
            SerializableSupplier<Component> iconFactory,
            List<String> writeRoles,
            List<String> readOnlyRoles,
            FormRouteProvider<ModelClass, FieldType, RepositoryType> form,
            @lombok.NonNull List<InternalFormElement<FieldType>> columns,
            List<RouteAction<FieldType, ModelClass>> actions,
            @lombok.Singular List<RouteFilter<FieldType>> filters,
            String parentRouteName,
            FieldType parentRouteField
    ) {
        this.dataStoreConfig = dataStoreConfig;
        this.title = title;
        this.parentField = parentField;
        this.defaultRoute = defaultRoute;
        this.factory = factory != null ? factory : new TreeGridRouteFactory<>();
        this.dialogFactory = dialogFactory;
        this.hiddenInMenu = hiddenInMenu;
        this.itemFactory = itemFactory != null ? itemFactory : new CardFactory<>();
        this.resourceProvider = resourceProvider;
        this.inlineEdit = inlineEdit;
        this.searchField = searchField;
        this.iconFactory = iconFactory;
        this.writeRoles = writeRoles;
        this.readOnlyRoles = readOnlyRoles;
        this.columns = columns;
        this.actions = actions;
        this.filters = filters;
        this.parentRouteName = parentRouteName;
        this.parentRouteField = parentRouteField;

        this.form = form != null ? form.inheritRoles(this) : null;
        if (this.form instanceof FormRoute<ModelClass, FieldType, RepositoryType> formRoute) {
            formRoute.dataStoreConfig(this.dataStoreConfig);
            if (formRoute.title() == null) {
                formRoute.title(this.title);
            }
        }
    }
}
