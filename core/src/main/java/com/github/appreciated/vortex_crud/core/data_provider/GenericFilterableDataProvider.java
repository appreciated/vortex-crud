package com.github.appreciated.vortex_crud.core.data_provider;

import java.util.function.Consumer;
import java.util.List;
import com.github.appreciated.vortex_crud.core.config.model.RouteFilter;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.vaadin.flow.data.provider.CallbackDataProvider;
import com.vaadin.flow.data.provider.Query;

import java.util.stream.Stream;

/**
 * A generic data provider that bridges Vaadin's {@link CallbackDataProvider} with
 * {@link VortexCrudDataStore}. It supports filtering by a specific field.
 *
 * @param <FieldType> The type of the field identifier (e.g., String for JPA, TableField for jOOQ).
 */
public class GenericFilterableDataProvider<FieldType> extends CallbackDataProvider<Object, String> {

    private Consumer<List<Object>> pageListener = page -> {};

    /**
     * Creates a new instance of {@code GenericFilterableDataProvider}.
     *
     * @param dataStore      The data store to fetch data from.
     * @param filterField    The field to apply filtering on. If null, no filtering is applied.
     * @param filters The default filters to apply.
     */
    public GenericFilterableDataProvider(VortexCrudDataStore<FieldType, ?> dataStore, FieldType filterField, java.util.List<RouteFilter<FieldType>> filters) {
        this(dataStore, filterField, filters, null);
    }

    /** @param orderField The field to order by, with empty values last. If null, records are ordered by their ID. */
    public GenericFilterableDataProvider(VortexCrudDataStore<FieldType, ?> dataStore, FieldType filterField, java.util.List<RouteFilter<FieldType>> filters, FieldType orderField) {
        super(
                query -> fetchFromDataStore(dataStore, filterField, filters, orderField, query),
                query -> countFromDataStore(dataStore, filterField, filters, query)
        );
    }

    /** Gets the records of every page before they are shown, for example to load what belongs to them with one query. */
    public GenericFilterableDataProvider<FieldType> onPage(Consumer<List<Object>> listener) {
        pageListener = listener;
        return this;
    }

    @Override
    public Stream<Object> fetchFromBackEnd(Query<Object, String> query) {
        List<Object> page = super.fetchFromBackEnd(query).toList();
        pageListener.accept(page);
        return page.stream();
    }

    private static <FieldType> Stream<Object> fetchFromDataStore(VortexCrudDataStore<FieldType, ?> dataStore, FieldType filterField, java.util.List<RouteFilter<FieldType>> filters, FieldType orderField, Query<Object, String> query) {
        String filterText = query.getFilter().orElse("");
        if (orderField != null) {
            FieldType searchField = filterText.isEmpty() ? null : filterField;
            return dataStore.getRecordsFromTableWhereColumnLikeAndFiltersEqualOrdered(searchField, filterText, filters, orderField, query.getOffset(), query.getLimit()).stream().map(obj -> (Object) obj);
        }
        if ((filterText.isEmpty() || filterField == null) && (filters == null || filters.isEmpty())) {
            return dataStore.getRecordsFromTable(query.getOffset(), query.getLimit()).stream().map(obj -> (Object) obj);
        } else if (filterText.isEmpty() || filterField == null) {
            return dataStore.getRecordsFromTableWhereFiltersEqual(filters, query.getOffset(), query.getLimit()).stream().map(obj -> (Object) obj);
        } else if (filters != null && !filters.isEmpty()) {
            return dataStore.getRecordsFromTableWhereColumnLikeAndFiltersEqual(filterField, filterText, filters, query.getOffset(), query.getLimit()).stream().map(obj -> (Object) obj);
        } else {
            return dataStore.getRecordsFromTableWhereColumnLike(filterField, filterText, query.getOffset(), query.getLimit()).stream().map(obj -> (Object) obj);
        }
    }

    private static <FieldType> int countFromDataStore(VortexCrudDataStore<FieldType, ?> dataStore, FieldType filterField, java.util.List<RouteFilter<FieldType>> filters, Query<Object, String> query) {
        String filterText = query.getFilter().orElse("");
        if ((filterText.isEmpty() || filterField == null) && (filters == null || filters.isEmpty())) {
            return dataStore.count();
        } else if (filterText.isEmpty() || filterField == null) {
            return dataStore.countWhereFiltersEqual(filters);
        } else if (filters != null && !filters.isEmpty()) {
            return dataStore.countWhereColumnLikeAndFiltersEqual(filterField, filterText, filters);
        } else {
            return dataStore.countWhereColumnLike(filterField, filterText);
        }
    }
}
