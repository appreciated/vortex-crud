package com.github.appreciated.vortex_forge.core.config.model;

import com.github.appreciated.vortex_forge.core.ui.actions.TrashActions;
import com.github.appreciated.vortex_forge.core.annotation.I18nKey;
import com.github.appreciated.vortex_forge.core.annotation.UsesI18nKeys;
import com.github.appreciated.vortex_forge.core.file_provider.VortexResourceProvider;
import com.github.appreciated.vortex_forge.core.ui.actions.RouteAction;
import com.github.appreciated.vortex_forge.core.ui.factories.dialog.VortexDialogFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.item.CardFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.item.VortexItemFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.route.VortexRouteFactory;
import com.github.appreciated.vortex_forge.core.ui.factories.route.list.ListRouteFactory;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.function.SerializableSupplier;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

import java.util.List;
import java.util.stream.Stream;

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

    private VortexRouteFactory<ModelClass, FieldType, RepositoryType> factory;

    private VortexDialogFactory<ModelClass, FieldType, RepositoryType> dialogFactory;

    private boolean hiddenInMenu;

    private VortexItemFactory<FieldType> itemFactory;

    private VortexResourceProvider resourceProvider;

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

    /** Lets users filter by the fields of the columns, each with an input that suits it, and share the result as a link. */
    @UsesI18nKeys({"list.filter.add", "list.filter.back", "list.filter.contains", "list.filter.empty", "list.filter.exact",
            "list.filter.exactly", "list.filter.from", "list.filter.invalid", "list.filter.last-30-days", "list.filter.more",
            "list.filter.next-30-days", "list.filter.no", "list.filter.past", "list.filter.remove", "list.filter.results",
            "list.filter.search", "list.filter.show-all", "list.filter.starting-from", "list.filter.this-week", "list.filter.to",
            "list.filter.today", "list.filter.truncated", "list.filter.up-to", "list.filter.whole-number", "list.filter.yes",
            "list.filter-by", "list.clear-filters"})
    private boolean filterBuilderEnabled;

    private boolean showCountBadge;

    private SerializableSupplier<Integer> countBadge;

    private boolean createButtonHidden;

    /** Retain the constructor used by unscoped lists. */
    public ListRoute(
            @lombok.NonNull DataStoreConfig<ModelClass, FieldType, RepositoryType> dataStoreConfig,
            @lombok.NonNull String title,
            boolean defaultRoute,
            VortexRouteFactory<ModelClass, FieldType, RepositoryType> factory,
            VortexDialogFactory<ModelClass, FieldType, RepositoryType> dialogFactory,
            boolean hiddenInMenu,
            VortexItemFactory<FieldType> itemFactory,
            VortexResourceProvider resourceProvider,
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
            VortexRouteFactory<ModelClass, FieldType, RepositoryType> factory,
            VortexDialogFactory<ModelClass, FieldType, RepositoryType> dialogFactory,
            boolean hiddenInMenu,
            VortexItemFactory<FieldType> itemFactory,
            VortexResourceProvider resourceProvider,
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
        boolean trash = dataStoreConfig.dataStoreInstance() != null && dataStoreConfig.dataStoreInstance().isTrash();
        this.actions = trash ? Stream.concat(TrashActions.<FieldType, ModelClass>all().stream(),
                actions == null ? Stream.of() : actions.stream()).toList() : actions;
        this.filters = filters;
        this.inlineEditable = inlineEditable;
        this.exportEnabled = exportEnabled;
        this.importEnabled = importEnabled;
        this.filterBuilderEnabled = filterBuilderEnabled;
        this.showCountBadge = showCountBadge;
        this.countBadge = countBadge;
        this.createButtonHidden = createButtonHidden || trash;

        // Inject parent's dataStoreConfig and title into child form
        // Records in the trash can't be edited
        this.form = form != null && !trash ? form.inheritRoles(this) : null;
        if (this.form != null && this.form instanceof FormRoute) {
            FormRoute<ModelClass, FieldType, RepositoryType> formRoute = (FormRoute<ModelClass, FieldType, RepositoryType>) this.form;
            formRoute.dataStoreConfig(this.dataStoreConfig);
            formRoute.title(this.title);
        }
    }
}
