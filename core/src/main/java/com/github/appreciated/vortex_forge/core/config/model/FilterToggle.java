package com.github.appreciated.vortex_forge.core.config.model;

import com.github.appreciated.vortex_forge.core.annotation.I18nKey;

import java.util.Objects;

/**
 * A filter that users switch on and off.
 *
 * @param filter applies while the toggle is on. Users for whom a {@link DynamicRouteFilter} has no value don't see the toggle
 */
public record FilterToggle<FieldType>(@I18nKey String label, RouteFilter<FieldType> filter) {

    public FilterToggle {
        Objects.requireNonNull(label, "label");
        Objects.requireNonNull(filter, "filter");
    }

    public boolean isAvailable() {
        return !(filter instanceof DynamicRouteFilter<?>) || filter.value() != null;
    }
}
