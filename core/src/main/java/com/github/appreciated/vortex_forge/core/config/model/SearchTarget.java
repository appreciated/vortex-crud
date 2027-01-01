package com.github.appreciated.vortex_forge.core.config.model;

import com.github.appreciated.vortex_forge.core.config.model.fields.ReferenceSearch;
import lombok.Builder;
import lombok.Getter;
import lombok.experimental.Accessors;

import java.util.List;

/** How the records of one route are found by the global search, and what it shows of them. */
@Accessors(fluent = true)
@Builder
@Getter
public class SearchTarget<ModelClass, FieldType, RepositoryType> implements ValidatableConfiguration {

    /** One of the routes of the application. It opens the record. */
    @lombok.NonNull
    private RouteRenderer<ModelClass, FieldType, RepositoryType> route;

    /** What identifies a record. By default the title field of the route, or its search field. */
    private FieldType titleField;

    /** Tells records with the same title apart. By default the first two other columns of a list. */
    private List<FieldType> descriptionFields;

    /**
     * Replaces the search in the search field of the route, for example to find typos or to rank the results. It has to
     * apply the filters of the route itself.
     */
    private ReferenceSearch search;
}
