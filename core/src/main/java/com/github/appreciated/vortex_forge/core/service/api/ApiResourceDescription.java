package com.github.appreciated.vortex_forge.core.service.api;

import com.github.appreciated.vortex_forge.core.config.model.ApiOperation;

import java.util.List;
import java.util.Set;

/** A resource as clients of one API version see it, from which API modules derive their schemas. */
public record ApiResourceDescription(String name, Set<ApiOperation> operations, List<ApiProperty> properties) {
}
