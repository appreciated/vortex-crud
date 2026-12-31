package com.github.appreciated.vortex_forge.core.config.model;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Filters records by a top-level key stored inside a JSON column (such as dynamic custom fields).
 * <p>
 * Backends translate this filter to database-native JSON extraction ({@code jsonb ->>} on PostgreSQL,
 * {@code json_extract} on SQLite) so filtering runs in the database instead of loading rows into Java.
 *
 * @param <FieldType> the type of field identifying the JSON storage column
 */
public final class JsonRouteFilter<FieldType> implements RouteFilter<FieldType> {

    private static final Pattern SAFE_KEY = Pattern.compile("^[A-Za-z0-9_.-]+$");

    private final FieldType field;
    private final String jsonKey;
    private final String value;
    private final boolean contains;

    public JsonRouteFilter(FieldType field, String jsonKey, Object value, boolean contains) {
        this.field = Objects.requireNonNull(field, "field");
        if (jsonKey == null || !SAFE_KEY.matcher(jsonKey).matches()) {
            throw new IllegalArgumentException("JSON key must match [A-Za-z0-9_.-]+: " + jsonKey);
        }
        this.jsonKey = jsonKey;
        this.value = value == null ? null : value.toString();
        this.contains = contains;
    }

    public static <FieldType> JsonRouteFilter<FieldType> equalsValue(FieldType field, String jsonKey, Object value) {
        return new JsonRouteFilter<>(field, jsonKey, value, false);
    }

    public static <FieldType> JsonRouteFilter<FieldType> containsValue(FieldType field, String jsonKey, String value) {
        return new JsonRouteFilter<>(field, jsonKey, value, true);
    }

    @Override
    public FieldType field() {
        return field;
    }

    public String jsonKey() {
        return jsonKey;
    }

    @Override
    public String value() {
        return value;
    }

    public boolean contains() {
        return contains;
    }
}
