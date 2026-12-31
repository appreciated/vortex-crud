package com.github.appreciated.vortex_forge.core.config.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.experimental.Accessors;

import java.util.List;
import java.util.Set;

/**
 * What an application offers to API clients for one datastore, independent of the protocol. Only the listed fields
 * and the record id are published, and records can only be read unless operations are added.
 */
@Accessors(fluent = true)
@AllArgsConstructor
@Builder
@Getter
public class ApiResource<ModelClass, FieldType, RepositoryType> implements AccessControlled, ValidatableConfiguration {

    @lombok.NonNull
    private DataStoreConfig<ModelClass, FieldType, RepositoryType> dataStoreConfig;

    @lombok.NonNull
    private List<ApiResourceField<FieldType>> fields;

    @Builder.Default
    @lombok.NonNull
    private Set<ApiOperation> operations = Set.of();

    /** Limits the records clients can reach. If a filter has no value, for example without a user, none are. */
    @Builder.Default
    @lombok.NonNull
    private List<RouteFilter<FieldType>> filters = List.of();

    private List<String> writeRoles;

    private List<String> readOnlyRoles;
}
