package com.github.appreciated.vortex_forge.core.config.model;

import java.util.Objects;

/**
 * Filter with an explicit comparison operator ({@link Operator}), translated into SQL/JPA Criteria
 * by both {@code JooqDataStore} and {@code JpaRepositoryDataStore}.
 */
public final class ComparisonRouteFilter<FieldType> implements RouteFilter<FieldType> {

    public enum Operator {
        EQUALS,
        NOT_EQUALS,
        CONTAINS,
        GREATER_THAN,
        LESS_THAN,
        AT_LEAST,
        AT_MOST,
        /** Neither has a value nor, for texts, an empty one. The value of the filter is ignored. */
        IS_EMPTY
    }

    private final FieldType field;
    private final Operator operator;
    private final Object value;

    public ComparisonRouteFilter(FieldType field, Operator operator, Object value) {
        this.field = Objects.requireNonNull(field, "field");
        this.operator = Objects.requireNonNull(operator, "operator");
        this.value = value;
    }

    @Override
    public FieldType field() {
        return field;
    }

    public Operator operator() {
        return operator;
    }

    @Override
    public Object value() {
        return value;
    }
}
