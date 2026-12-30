package com.github.appreciated.vortex_crud.core.config.model;

import com.github.appreciated.vortex_crud.core.annotation.I18nKey;
import com.github.appreciated.vortex_crud.core.annotation.UsesI18nKeys;
import com.github.appreciated.vortex_crud.core.file_provider.VortexCrudResourceProvider;
import com.github.appreciated.vortex_crud.core.ui.actions.RouteAction;
import com.github.appreciated.vortex_crud.core.ui.factories.dialog.VortexCrudDialogFactory;
import com.github.appreciated.vortex_crud.core.ui.factories.item.CardFactory;
import com.github.appreciated.vortex_crud.core.ui.factories.item.VortexCrudItemFactory;
import com.github.appreciated.vortex_crud.core.ui.factories.route.VortexCrudRouteFactory;
import com.github.appreciated.vortex_crud.core.ui.factories.route.list.ListRouteFactory;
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
@UsesI18nKeys("empty.no-items")
public class ListRoute<ModelClass, FieldType, RepositoryType> implements RouteRendererSingleChild<ModelClass, FieldType, RepositoryType>, AccessControlled {

    @lombok.NonNull
    private DataStoreConfig<ModelClass, FieldType, RepositoryType> dataStoreConfig;

    @I18nKey
    @lombok.NonNull
    private String title;

    private boolean defaultRoute;

    private VortexCrudRouteFactory<ModelClass, FieldType, RepositoryType> factory;

    private VortexCrudDialogFactory<ModelClass, FieldType, RepositoryType> dialogFactory;

    private boolean hiddenInMenu;

    private VortexCrudItemFactory<FieldType> itemFactory;

    private VortexCrudResourceProvider resourceProvider;

    @UsesI18nKeys("search.caption")
    private FieldType searchField;

    @lombok.Setter
    @UsesI18nKeys({"list.filter", "list.filter-by", "list.clear-filters"})
    private List<FieldType> filterableColumns = List.of();

    /** Optional parent from the URL, used for both list filtering and create dialogs. */
    private String parentRouteName;
    private FieldType parentRouteField;

    private SerializableSupplier<Component> iconFactory;

    private List<String> writeRoles;

    private List<String> readOnlyRoles;

    private FormRouteProvider<ModelClass, FieldType, RepositoryType> form;

    @lombok.NonNull
    private List<InternalFormElement<FieldType>> columns;

    private List<RouteAction<FieldType, ModelClass>> actions;

    @lombok.Singular
    private List<RouteFilter<FieldType>> filters;

    @UsesI18nKeys({"button.save.title", "button.cancel.title", "grid.undo"})
    private boolean inlineEditable;

    @UsesI18nKeys({"list.export.csv", "list.export.json"})
    private boolean exportEnabled;

    @UsesI18nKeys({"list.import.title", "list.import.button", "list.import.completed"})
    private boolean importEnabled;

    @UsesI18nKeys({"list.filter.add", "list.filter.field", "list.filter.operator", "list.filter.value", "list.clear-filters"})
    private boolean filterBuilderEnabled;

    private boolean showCountBadge;

    private SerializableSupplier<Integer> countBadge;

    private boolean createButtonHidden;

    /** Retain the constructor used by unscoped lists. */
    public ListRoute(
            @lombok.NonNull DataStoreConfig<ModelClass, FieldType, RepositoryType> dataStoreConfig,
            @lombok.NonNull String title,
            boolean defaultRoute,
            VortexCrudRouteFactory<ModelClass, FieldType, RepositoryType> factory,
            VortexCrudDialogFactory<ModelClass, FieldType, RepositoryType> dialogFactory,
            boolean hiddenInMenu,
            VortexCrudItemFactory<FieldType> itemFactory,
            VortexCrudResourceProvider resourceProvider,
            FieldType searchField,
            SerializableSupplier<Component> iconFactory,
            List<String> writeRoles,
            List<String> readOnlyRoles,
            FormRouteProvider<ModelClass, FieldType, RepositoryType> form,
            @lombok.NonNull List<InternalFormElement<FieldType>> columns,
            List<RouteAction<FieldType, ModelClass>> actions,
            List<RouteFilter<FieldType>> filters
    ) {
        this(dataStoreConfig, title, defaultRoute, factory, dialogFactory, hiddenInMenu, itemFactory,
                resourceProvider, searchField, null, null, iconFactory, writeRoles, readOnlyRoles,
                form, columns, actions, filters, false, false, false, false, false, null, false);
    }

    @Builder
    public ListRoute(
            @lombok.NonNull DataStoreConfig<ModelClass, FieldType, RepositoryType> dataStoreConfig,
            @lombok.NonNull String title,
            boolean defaultRoute,
            VortexCrudRouteFactory<ModelClass, FieldType, RepositoryType> factory,
            VortexCrudDialogFactory<ModelClass, FieldType, RepositoryType> dialogFactory,
            boolean hiddenInMenu,
            VortexCrudItemFactory<FieldType> itemFactory,
            VortexCrudResourceProvider resourceProvider,
            FieldType searchField,
            String parentRouteName,
            FieldType parentRouteField,
            SerializableSupplier<Component> iconFactory,
            List<String> writeRoles,
            List<String> readOnlyRoles,
            FormRouteProvider<ModelClass, FieldType, RepositoryType> form,
            @lombok.NonNull List<InternalFormElement<FieldType>> columns,
            List<RouteAction<FieldType, ModelClass>> actions,
            @lombok.Singular List<RouteFilter<FieldType>> filters,
            boolean inlineEditable,
            boolean exportEnabled,
            boolean importEnabled,
            boolean filterBuilderEnabled,
            boolean showCountBadge,
            SerializableSupplier<Integer> countBadge,
            boolean createButtonHidden
    ) {
        this.dataStoreConfig = dataStoreConfig;
        this.title = title;
        this.defaultRoute = defaultRoute;
        this.factory = factory != null ? factory : new ListRouteFactory<>();
        this.dialogFactory = dialogFactory;
        this.hiddenInMenu = hiddenInMenu;
        this.itemFactory = itemFactory != null ? itemFactory : new CardFactory<>();
        this.resourceProvider = resourceProvider;
        this.searchField = searchField;
        if ((parentRouteName == null) != (parentRouteField == null)) {
            throw new IllegalArgumentException("List routes require both parentRouteName and parentRouteField when scoped");
        }
        this.parentRouteName = parentRouteName;
        this.parentRouteField = parentRouteField;
        this.iconFactory = iconFactory;
        this.writeRoles = writeRoles;
        this.readOnlyRoles = readOnlyRoles;
        this.columns = columns;
        this.actions = actions;
        this.filters = filters;
        this.inlineEditable = inlineEditable;
        this.exportEnabled = exportEnabled;
        this.importEnabled = importEnabled;
        this.filterBuilderEnabled = filterBuilderEnabled;
        this.showCountBadge = showCountBadge;
        this.countBadge = countBadge;
        this.createButtonHidden = createButtonHidden;

        // Inject parent's dataStoreConfig and title into child form
        this.form = form != null ? form.inheritRoles(this) : null;
        if (this.form != null && this.form instanceof FormRoute) {
            FormRoute<ModelClass, FieldType, RepositoryType> formRoute = (FormRoute<ModelClass, FieldType, RepositoryType>) this.form;
            formRoute.dataStoreConfig(this.dataStoreConfig);
            formRoute.title(this.title);
        }
    }
}
