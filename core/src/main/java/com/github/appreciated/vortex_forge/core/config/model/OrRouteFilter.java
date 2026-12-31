package com.github.appreciated.vortex_forge.core.config.model;

import java.util.List;
import java.util.Objects;

/**
 * Combines multiple {@link RouteFilter} instances with logical OR.
 * Evaluated directly in the database by {@code JooqDataStore} and {@code JpaRepositoryDataStore}.
 */
public final class OrRouteFilter<FieldType> implements RouteFilter<FieldType> {

    private final List<RouteFilter<FieldType>> filters;

    public OrRouteFilter(List<RouteFilter<FieldType>> filters) {
        this.filters = filters == null ? List.of() : List.copyOf(filters);
    }

    @SafeVarargs
    public static <FieldType> OrRouteFilter<FieldType> of(RouteFilter<FieldType>... filters) {
        return new OrRouteFilter<>(List.of(Objects.requireNonNull(filters)));
    }

    public List<RouteFilter<FieldType>> filters() {
        return filters;
    }

    @Override
    public FieldType field() {
        return filters.isEmpty() ? null : filters.get(0).field();
    }

    @Override
    public Object value() {
        return filters;
    }
}
