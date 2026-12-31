package com.github.appreciated.vortex_forge.core.config.model;

/** Case-insensitive literal substring match on a text field. */
public record ContainsRouteFilter<FieldType>(FieldType field, String value) implements RouteFilter<FieldType> {
}
