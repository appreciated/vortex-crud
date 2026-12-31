package com.github.appreciated.vortex_forge.core.service.api;

import java.util.List;

/**
 * A field as clients of one API version see it.
 *
 * @param options allowed values of a select, otherwise empty
 */
public record ApiProperty(String name, ApiFieldType type, boolean readOnly, boolean required, boolean filterable, List<String> options) {
}
