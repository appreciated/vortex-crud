package com.github.appreciated.vortex_crud.core.ui.factories.route.list;

import java.util.function.Consumer;
import java.util.function.IntConsumer;
import com.github.appreciated.vortex_crud.core.config.VortexCrudPathToRouteResolver;
import com.github.appreciated.vortex_crud.core.config.model.*;
import com.github.appreciated.vortex_crud.core.data_provider.GenericFilterableDataProvider;
import com.github.appreciated.vortex_crud.core.entity.VortexCrudDataStoreUtilStrategy;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.core.ui.icons.VortexCrudIcon;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.grid.HeaderRow;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.value.ValueChangeMode;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A custom {@link Grid} component for displaying {@link Object} objects with lazy loading. This grid is
 * configured with a data provider that retrieves and counts records dynamically based on the specified table in the
 * {@link RouteRenderer}. It also supports click events for rows to navigate to a detailed view of each entity.
 */

@CssImport("./vortex-column-filters.css")
public class GenericEntityGrid<ModelClass, FieldType, RepositoryType> extends Grid<Object> {

    private final  VortexCrudPathToRouteResolver routeResolver;
    private final VortexCrudDataStoreUtilStrategy dataStoreUtil;
    private final java.util.List<Consumer<java.util.List<Object>>> pageListeners = new ArrayList<>();
    private final java.util.List<TextField> filterInputs = new ArrayList<>();
    private IntConsumer filterCountListener = count -> {};

    public GenericEntityGrid( VortexCrudPathToRouteResolver routeResolver,
                             ListRoute<?, ?, ?> routeRenderer,
                             VortexCrudContext<ModelClass, FieldType, RepositoryType> context
    ) {
        this.routeResolver = routeResolver;
        this.dataStoreUtil = context.dataStoreUtil();
        addThemeVariants(GridVariant.LUMO_NO_BORDER);
        ListRoute<ModelClass, FieldType, RepositoryType> typedRouteRenderer =
                (ListRoute<ModelClass, FieldType, RepositoryType>) routeRenderer;
        DataStoreConfig<ModelClass, FieldType, RepositoryType> tables = typedRouteRenderer.dataStoreConfig();
        RepositoryType table = tables.factory();
        VortexCrudDataStore<FieldType, ?> dataStore = (VortexCrudDataStore<FieldType, ?>) tables.dataStoreInstance();

        var filters = new java.util.ArrayList<RouteFilter<FieldType>>();
        if (typedRouteRenderer.filters() != null) filters.addAll(typedRouteRenderer.filters());
        if (typedRouteRenderer.parentRouteField() != null) {
            Object parentId = routeResolver.getRouteIdContext(routeResolver.determineViewIndex())
                    .getIdForRoute(typedRouteRenderer.parentRouteName());
            filters.add(new StaticRouteFilter<>(typedRouteRenderer.parentRouteField(),
                    java.util.Objects.requireNonNull(parentId, "Missing list parent")));
        }
        var activeFilters = new ArrayList<>(filters);
        var columnFilters = typedRouteRenderer.filterableColumns();
        var dataProvider = new GenericFilterableDataProvider<>(dataStore,
                columnFilters.isEmpty() ? typedRouteRenderer.searchField() : null, activeFilters)
                .onPage(page -> pageListeners.forEach(listener -> listener.accept(page)))
                .withConfigurableFilter();

        Map<?, Field<ModelClass, FieldType, RepositoryType>> fieldsConfig = tables.fields();
        var inputs = new LinkedHashMap<Column<Object>, TextField>();
        var values = new LinkedHashMap<FieldType, String>();

        for (InternalFormElement<FieldType> field : typedRouteRenderer.columns()) {
            FieldType fieldName = field.field();
            Field<ModelClass, FieldType, RepositoryType> dataStoreField = fieldsConfig.get(fieldName);
            int previousColumns = getColumns().size();
            context.columnCallbackRegistry().getCallback(typedRouteRenderer).addColumn(this, field, table, dataStoreField);
            if (columnFilters.contains(fieldName) && getColumns().size() == previousColumns + 1) {
                var input = new TextField();
                input.setAriaLabel(getTranslation("list.filter-by", getTranslation(field.label())));
                input.setPlaceholder(getTranslation("list.filter"));
                var searchIcon = context.iconSet().create(VortexCrudIcon.SEARCH);
                searchIcon.getElement().setAttribute("aria-hidden", "true");
                input.setPrefixComponent(searchIcon);
                input.addClassName("vortex-column-filter");
                input.setClearButtonVisible(true);
                input.setWidthFull();
                input.setValueChangeMode(ValueChangeMode.LAZY);
                input.addThemeName("small");
                input.addValueChangeListener(event -> {
                    if (event.getValue().isBlank()) values.remove(fieldName);
                    else values.put(fieldName, event.getValue().strip());
                    activeFilters.clear();
                    activeFilters.addAll(filters);
                    values.forEach((key, value) -> activeFilters.add(new ContainsRouteFilter<>(key, value)));
                    filterCountListener.accept(values.size());
                    dataProvider.refreshAll();
                });
                filterInputs.add(input);
                inputs.put(getColumns().getLast(), input);
            }
        }
        if (!inputs.isEmpty()) {
            HeaderRow row = appendHeaderRow();
            getColumns().forEach(column -> row.getCell(column).setPartName("vortex-column-filter-cell"));
            inputs.forEach((column, input) -> row.getCell(column).setComponent(input));
        }

        setEmptyStateText(getTranslation("empty.no-items"));
        setDataProvider(dataProvider);
        setSizeFull();
        // In a layout without a fixed height, the list would otherwise grow and render every record
        setMaxHeight("100dvh");
        addItemClickListener(event -> onItemClick(event.getItem()));
    }

    /** Columns use it to load what they show for all records of a page at once. */
    public void addPageListener(Consumer<java.util.List<Object>> listener) {
        pageListeners.add(listener);
    }

    public void onActiveFilterCountChanged(IntConsumer listener) {
        this.filterCountListener = listener != null ? listener : count -> {};
    }

    public void clearColumnFilters() {
        filterInputs.forEach(TextField::clear);
    }

    /**
     * Handles click events for each entity row, navigating to the detailed view based on the entity's ID.
     *
     * @param entity the clicked Object
     */
    private void onItemClick(Object entity) {
        String id = dataStoreUtil.getId(entity);
        String nextRoute = routeResolver.buildPathUpToIndex(routeResolver.determineViewIndex(), id);
        getUI().ifPresent(ui -> ui.navigate(nextRoute));
    }
}
