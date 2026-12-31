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
        LESS_THAN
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
