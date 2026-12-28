package com.github.appreciated.vortex_crud.api.graphql;

import com.github.appreciated.vortex_crud.core.config.model.ApiOperation;
import com.github.appreciated.vortex_crud.core.service.api.ApiAttribute;
import com.github.appreciated.vortex_crud.core.service.api.ApiFieldType;
import com.github.appreciated.vortex_crud.core.service.api.ApiResourceDefinition;
import com.github.appreciated.vortex_crud.core.service.api.ApiResourceService;
import graphql.Scalars;
import graphql.schema.DataFetcher;
import graphql.schema.FieldCoordinates;
import graphql.schema.GraphQLArgument;
import graphql.schema.GraphQLCodeRegistry;
import graphql.schema.GraphQLFieldDefinition;
import graphql.schema.GraphQLInputObjectType;
import graphql.schema.GraphQLInputType;
import graphql.schema.GraphQLList;
import graphql.schema.GraphQLNonNull;
import graphql.schema.GraphQLObjectType;
import graphql.schema.GraphQLOutputType;
import graphql.schema.GraphQLScalarType;
import graphql.schema.GraphQLSchema;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Derives the schema from the published resources. A resource {@code projects} becomes the queries {@code projects}
 * and {@code projectsById} and the mutations {@code createProjects}, {@code updateProjects} and {@code deleteProjects}.
 */
class GraphQlSchemaFactory {

    private static final String QUERY = "Query";
    private static final String MUTATION = "Mutation";

    private final ApiResourceService<?, ?, ?> resources;
    private final GraphQLObjectType.Builder query = GraphQLObjectType.newObject().name(QUERY);
    private final GraphQLObjectType.Builder mutation = GraphQLObjectType.newObject().name(MUTATION);
    private final GraphQLCodeRegistry.Builder fetchers = GraphQLCodeRegistry.newCodeRegistry();
    private final Set<String> names = new HashSet<>();
    private boolean hasMutations;

    GraphQlSchemaFactory(ApiResourceService<?, ?, ?> resources) {
        this.resources = resources;
    }

    GraphQLSchema create() {
        if (resources.definitions().isEmpty()) {
            throw new IllegalStateException("The GraphQL module needs at least one resource in Application.apiResources()");
        }
        resources.definitions().forEach(this::addResource);
        return GraphQLSchema.newSchema()
                .query(query)
                .mutation(hasMutations ? mutation.build() : null)
                .codeRegistry(fetchers.build())
                .build();
    }

    private void addResource(ApiResourceDefinition<?, ?, ?> definition) {
        String resource = definition.name();
        String type = pascalCase(resource);
        String field = Character.toLowerCase(type.charAt(0)) + type.substring(1);

        GraphQLObjectType record = recordType(type, definition);
        GraphQLObjectType page = GraphQLObjectType.newObject().name(type + "Page")
                .field(output("items", GraphQLNonNull.nonNull(GraphQLList.list(GraphQLNonNull.nonNull(record)))))
                .field(output("page", GraphQLNonNull.nonNull(Scalars.GraphQLInt)))
                .field(output("size", GraphQLNonNull.nonNull(Scalars.GraphQLInt)))
                .field(output("total", GraphQLNonNull.nonNull(Scalars.GraphQLInt)))
                .build();
        GraphQLArgument id = argument("id", GraphQLNonNull.nonNull(Scalars.GraphQLID));

        GraphQLFieldDefinition.Builder list = output(field, GraphQLNonNull.nonNull(page))
                .argument(argument("page", GraphQLNonNull.nonNull(Scalars.GraphQLInt)).transform(a -> a.defaultValueProgrammatic(0)))
                .argument(argument("size", GraphQLNonNull.nonNull(Scalars.GraphQLInt)).transform(a -> a.defaultValueProgrammatic(ApiResourceService.DEFAULT_PAGE_SIZE)));
        Predicate<ApiAttribute<?, ?, ?>> filterable = attribute ->
                attribute.type() != ApiFieldType.SELECT_LIST && attribute.type() != ApiFieldType.FILE;
        if (definition.attributes().stream().anyMatch(filterable)) {
            list.argument(argument("filter", inputType(type + "Filter", definition, filterable)));
        }
        addQuery(list, environment -> {
            Map<String, Object> filter = environment.getArgument("filter");
            return resources.list(resource, filter != null ? filter : Map.of(), environment.getArgument("page"), environment.getArgument("size"));
        });
        addQuery(output(field + "ById", record).argument(id),
                environment -> resources.get(resource, environment.getArgument("id")));

        Predicate<ApiAttribute<?, ?, ?>> writable = attribute -> !attribute.readOnly();
        boolean hasInput = definition.attributes().stream().anyMatch(writable);
        GraphQLArgument input = hasInput
                ? argument("input", GraphQLNonNull.nonNull(inputType(type + "Input", definition, writable)))
                : null;
        if (hasInput && definition.operations().contains(ApiOperation.CREATE)) {
            addMutation(output("create" + type, record).argument(input),
                    environment -> resources.create(resource, environment.getArgument("input")));
        }
        if (hasInput && definition.operations().contains(ApiOperation.UPDATE)) {
            addMutation(output("update" + type, record).argument(id).argument(input),
                    environment -> resources.update(resource, environment.getArgument("id"), environment.getArgument("input")));
        }
        if (definition.operations().contains(ApiOperation.DELETE)) {
            addMutation(output("delete" + type, Scalars.GraphQLID).argument(id), environment -> {
                resources.delete(resource, environment.getArgument("id"));
                return environment.getArgument("id");
            });
        }
    }

    private void addQuery(GraphQLFieldDefinition.Builder builder, DataFetcher<?> fetcher) {
        GraphQLFieldDefinition field = builder.build();
        requireUnique(field);
        query.field(field);
        fetchers.dataFetcher(FieldCoordinates.coordinates(QUERY, field.getName()), fetcher);
    }

    private void addMutation(GraphQLFieldDefinition.Builder builder, DataFetcher<?> fetcher) {
        GraphQLFieldDefinition field = builder.build();
        requireUnique(field);
        mutation.field(field);
        fetchers.dataFetcher(FieldCoordinates.coordinates(MUTATION, field.getName()), fetcher);
        hasMutations = true;
    }

    private void requireUnique(GraphQLFieldDefinition field) {
        if (!names.add(field.getName())) {
            throw new IllegalStateException("Two API resources lead to the same GraphQL name '" + field.getName() + "'");
        }
    }

    private GraphQLObjectType recordType(String name, ApiResourceDefinition<?, ?, ?> definition) {
        GraphQLObjectType.Builder type = GraphQLObjectType.newObject().name(name)
                .field(output(ApiResourceDefinition.ID, GraphQLNonNull.nonNull(Scalars.GraphQLID)));
        definition.attributes().forEach(attribute -> type.field(output(attribute.name(),
                attribute.type() == ApiFieldType.SELECT_LIST ? GraphQLList.list(Scalars.GraphQLString) : scalar(attribute.type()))));
        return type.build();
    }

    private GraphQLInputObjectType inputType(String name, ApiResourceDefinition<?, ?, ?> definition, Predicate<ApiAttribute<?, ?, ?>> included) {
        GraphQLInputObjectType.Builder type = GraphQLInputObjectType.newInputObject().name(name);
        definition.attributes().stream().filter(included).forEach(attribute -> type.field(field -> field
                .name(attribute.name())
                .type(attribute.type() == ApiFieldType.SELECT_LIST ? GraphQLList.list(Scalars.GraphQLString) : scalar(attribute.type()))));
        return type.build();
    }

    private GraphQLScalarType scalar(ApiFieldType type) {
        return switch (type) {
            case ID, REFERENCE -> Scalars.GraphQLID;
            case INTEGER -> Scalars.GraphQLInt;
            case DOUBLE -> Scalars.GraphQLFloat;
            case DECIMAL -> DecimalScalar.TYPE;
            case BOOLEAN -> Scalars.GraphQLBoolean;
            case TEXT, DATE, DATE_TIME, SELECT, SELECT_LIST, FILE -> Scalars.GraphQLString;
        };
    }

    private GraphQLFieldDefinition.Builder output(String name, GraphQLOutputType type) {
        return GraphQLFieldDefinition.newFieldDefinition().name(name).type(type);
    }

    private GraphQLArgument argument(String name, GraphQLInputType type) {
        return GraphQLArgument.newArgument().name(name).type(type).build();
    }

    private String pascalCase(String resource) {
        StringBuilder name = new StringBuilder();
        List.of(resource.split("-")).forEach(part -> name.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1)));
        return name.toString();
    }
}
