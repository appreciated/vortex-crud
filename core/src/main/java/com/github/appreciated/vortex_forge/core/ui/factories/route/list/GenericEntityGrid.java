package com.github.appreciated.vortex_forge.core.ui.factories.route.list;

import java.time.LocalDateTime;
import java.util.function.UnaryOperator;
import com.github.appreciated.vortex_forge.core.ui.UserTime;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import com.github.appreciated.vortex_forge.core.config.VortexPathToRouteResolver;
import com.github.appreciated.vortex_forge.core.config.model.*;
import com.github.appreciated.vortex_forge.core.config.model.fields.DateField;
import com.github.appreciated.vortex_forge.core.config.model.fields.DateTimePickerField;
import com.github.appreciated.vortex_forge.core.data_provider.GenericFilterableDataProvider;
import com.github.appreciated.vortex_forge.core.entity.VortexDataStoreUtilStrategy;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.service.VortexContext;
import com.github.appreciated.vortex_forge.core.ui.actions.MultiEntityRouteAction;
import com.github.appreciated.vortex_forge.core.ui.actions.SingleEntityRouteAction;
import com.github.appreciated.vortex_forge.core.ui.icons.VortexIcon;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HasValue;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.grid.HeaderRow;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.provider.ConfigurableFilterDataProvider;
import com.vaadin.flow.data.value.ValueChangeMode;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * A custom {@link Grid} component for displaying {@link Object} objects with lazy loading. This grid is
 * configured with a data provider that retrieves and counts records dynamically based on the specified table in the
 * {@link RouteRenderer}. It supports click navigation, multi-select bulk actions, inline editing,
 * column filters, and the filters of a {@link FilterBar}.
 */
@CssImport("./vortex-column-filters.css")
public class GenericEntityGrid<ModelClass, FieldType, RepositoryType> extends Grid<Object> {

    private final VortexPathToRouteResolver routeResolver;
    private final VortexDataStoreUtilStrategy dataStoreUtil;
    private final java.util.List<Consumer<java.util.List<Object>>> pageListeners = new ArrayList<>();
    private final java.util.List<HasValue<?, ?>> filterInputs = new ArrayList<>();
    private final java.util.List<RouteFilter<FieldType>> baseFilters = new ArrayList<>();
    private final java.util.List<RouteFilter<FieldType>> activeFilters = new ArrayList<>();
    private final Map<FieldType, java.util.List<RouteFilter<FieldType>>> barFilters = new LinkedHashMap<>();
    private final VortexDataStore<FieldType, ?> dataStore;
    private final FieldType searchField;
    private final Map<FieldType, RouteFilter<FieldType>> columnFilterValues = new LinkedHashMap<>();
    private final Map<?, Field<ModelClass, FieldType, RepositoryType>> fieldsConfig;
    private final ConfigurableFilterDataProvider<Object, Void, String> configurableDataProvider;
    private IntConsumer filterCountListener = count -> {};
    private Button undoButton;

    @SuppressWarnings("unchecked")
    public GenericEntityGrid(VortexPathToRouteResolver routeResolver,
                             ListRoute<?, ?, ?> routeRenderer,
                             VortexContext<ModelClass, FieldType, RepositoryType> context) {
        this.routeResolver = routeResolver;
        this.dataStoreUtil = context.dataStoreUtil();
        addThemeVariants(GridVariant.LUMO_NO_BORDER);
        ListRoute<ModelClass, FieldType, RepositoryType> typedRouteRenderer =
                (ListRoute<ModelClass, FieldType, RepositoryType>) routeRenderer;
        DataStoreConfig<ModelClass, FieldType, RepositoryType> tables = typedRouteRenderer.dataStoreConfig();
        RepositoryType table = tables.factory();
        dataStore = (VortexDataStore<FieldType, ?>) tables.dataStoreInstance();

        if (typedRouteRenderer.filters() != null) baseFilters.addAll(typedRouteRenderer.filters());
        if (typedRouteRenderer.parentRouteField() != null) {
            Object parentId = routeResolver.getRouteIdContext(routeResolver.determineViewIndex())
                    .getIdForRoute(typedRouteRenderer.parentRouteName());
            baseFilters.add(new StaticRouteFilter<>(typedRouteRenderer.parentRouteField(),
                    java.util.Objects.requireNonNull(parentId, "Missing list parent")));
        }
        activeFilters.addAll(baseFilters);
        var columnFilters = typedRouteRenderer.filterableColumns();
        searchField = columnFilters.isEmpty() ? typedRouteRenderer.searchField() : null;
        configurableDataProvider = new GenericFilterableDataProvider<>(dataStore, searchField, activeFilters)
                .onPage(page -> pageListeners.forEach(listener -> listener.accept(page)))
                .withConfigurableFilter();

        this.fieldsConfig = tables.fields();
        var inputs = new LinkedHashMap<Column<Object>, Component>();
        var fieldColumns = new LinkedHashMap<FieldType, Column<Object>>();

        for (InternalFormElement<FieldType> field : typedRouteRenderer.columns()) {
            FieldType fieldName = field.field();
            Field<ModelClass, FieldType, RepositoryType> dataStoreField = fieldsConfig.get(fieldName);
            int previousColumns = getColumns().size();
            context.columnCallbackRegistry().getCallback(typedRouteRenderer).addColumn(this, field, table, dataStoreField);
            if (getColumns().size() == previousColumns + 1) {
                Column<Object> added = getColumns().getLast();
                fieldColumns.put(fieldName, added);
                if (columnFilters.contains(fieldName)) {
                    if (dataStoreField instanceof DateField<?, ?, ?> || dataStoreField instanceof DateTimePickerField<?, ?, ?>) {
                        DatePicker picker = new DatePicker();
                        picker.setLocale(getLocale());
                        picker.setAriaLabel(getTranslation("list.filter-by", getTranslation(field.label())));
                        picker.setPlaceholder(getTranslation("list.filter"));
                        picker.addClassName("vortex-column-filter");
                        picker.setClearButtonVisible(true);
                        picker.setWidthFull();
                        picker.addThemeName("small");
                        boolean isDateTime = dataStoreField instanceof DateTimePickerField<?, ?, ?>;
                        UnaryOperator<LocalDateTime> stored = dataStoreField instanceof DateTimePickerField<?, ?, ?> time && time.moment()
                                ? UserTime::stored : UnaryOperator.identity();
                        picker.addValueChangeListener(event -> {
                            if (event.getValue() == null) {
                                columnFilterValues.remove(fieldName);
                            } else if (isDateTime) {
                                columnFilterValues.put(fieldName, new PeriodRouteFilter<>(
                                        fieldName, null, stored.apply(event.getValue().atStartOfDay()), stored.apply(event.getValue().atTime(23, 59, 59))));
                            } else {
                                columnFilterValues.put(fieldName, new StaticRouteFilter<>(fieldName, event.getValue()));
                            }
                            rebuildActiveFilters();
                        });
                        filterInputs.add(picker);
                        inputs.put(added, picker);
                    } else {
                        var input = new TextField();
                        input.setAriaLabel(getTranslation("list.filter-by", getTranslation(field.label())));
                        input.setPlaceholder(getTranslation("list.filter"));
                        var searchIcon = context.iconSet().create(VortexIcon.SEARCH);
                        searchIcon.getElement().setAttribute("aria-hidden", "true");
                        input.setPrefixComponent(searchIcon);
                        input.addClassName("vortex-column-filter");
                        input.setClearButtonVisible(true);
                        input.setWidthFull();
                        input.setValueChangeMode(ValueChangeMode.LAZY);
                        input.addThemeName("small");
                        input.addValueChangeListener(event -> {
                            if (event.getValue().isBlank()) columnFilterValues.remove(fieldName);
                            else columnFilterValues.put(fieldName, new ContainsRouteFilter<>(fieldName, event.getValue().strip()));
                            rebuildActiveFilters();
                        });
                        filterInputs.add(input);
                        inputs.put(added, input);
                    }
                }
            }
        }
        if (!inputs.isEmpty()) {
            HeaderRow row = appendHeaderRow();
            getColumns().forEach(column -> row.getCell(column).setPartName("vortex-column-filter-cell"));
            inputs.forEach((column, input) -> row.getCell(column).setComponent(input));
        }

        boolean multiSelect = typedRouteRenderer.actions() != null && typedRouteRenderer.actions().stream()
                .anyMatch(a -> a instanceof MultiEntityRouteAction<?, ?> || a instanceof SingleEntityRouteAction<?, ?>);
        if (multiSelect) {
            setSelectionMode(SelectionMode.MULTI);
        }

        if (typedRouteRenderer.inlineEditable() && context.canWrite(typedRouteRenderer)) {
            GridInlineEditor<ModelClass, FieldType, RepositoryType> inlineEditor =
                    new GridInlineEditor<>(this, typedRouteRenderer, context, fieldColumns);
            this.undoButton = inlineEditor.undoButton();
        }

        setEmptyStateText(getTranslation("empty.no-items"));
        setDataProvider(configurableDataProvider);
        setSizeFull();
        // In a layout without a fixed height, the list would otherwise grow and render every record
        setMaxHeight("100dvh");
        if (!typedRouteRenderer.inlineEditable() && !dataStore.isTrash()) {
            addItemClickListener(event -> onItemClick(event.getItem()));
        }
    }

    private void rebuildActiveFilters() {
        activeFilters.clear();
        activeFilters.addAll(baseFilters);
        activeFilters.addAll(columnFilterValues.values());
        barFilters.values().forEach(activeFilters::addAll);
        filterCountListener.accept(columnFilterValues.size() + barFilters.size());
        configurableDataProvider.refreshAll();
    }

    void setBarFilters(Map<FieldType, java.util.List<RouteFilter<FieldType>>> filters) {
        barFilters.clear();
        barFilters.putAll(filters);
        rebuildActiveFilters();
    }

    /** How many records each value of a field would show. The filter of the field itself doesn't count, because it is about to change. */
    Map<Object, Long> countValues(FieldType field, String searchText, int limit) {
        java.util.List<RouteFilter<FieldType>> others = new ArrayList<>(baseFilters);
        others.addAll(columnFilterValues.values());
        barFilters.forEach((other, filters) -> {
            if (!other.equals(field)) others.addAll(filters);
        });
        return dataStore.countValues(field, searchField, searchText, others, limit);
    }

    public java.util.List<RouteFilter<FieldType>> activeFilters() {
        return Collections.unmodifiableList(activeFilters);
    }

    public Optional<Button> undoButton() {
        return Optional.ofNullable(undoButton);
    }

    /** Columns use it to load what they show for all records of a page at once. */
    Map<?, Field<ModelClass, FieldType, RepositoryType>> fieldsConfig() {
        return fieldsConfig;
    }

    public void addPageListener(Consumer<java.util.List<Object>> listener) {
        pageListeners.add(listener);
    }

    public void onActiveFilterCountChanged(IntConsumer listener) {
        this.filterCountListener = listener != null ? listener : count -> {};
    }

    public void clearColumnFilters() {
        filterInputs.forEach(HasValue::clear);
    }

    private void onItemClick(Object entity) {
        String id = dataStoreUtil.getId(entity);
        String nextRoute = routeResolver.buildPathUpToIndex(routeResolver.determineViewIndex(), id);
        getUI().ifPresent(ui -> ui.navigate(nextRoute));
    }
}
