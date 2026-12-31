package com.github.appreciated.vortex_forge.api.graphql;

import com.github.appreciated.vortex_forge.core.config.model.ApiOperation;
import com.github.appreciated.vortex_forge.core.service.api.ApiFieldType;
import com.github.appreciated.vortex_forge.core.service.api.ApiProperty;
import com.github.appreciated.vortex_forge.core.service.api.ApiResourceDefinition;
import com.github.appreciated.vortex_forge.core.service.api.ApiResourceDescription;
import com.github.appreciated.vortex_forge.core.service.api.ApiResourceService;
import com.github.appreciated.vortex_forge.core.service.api.ApiVersion;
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

    private final ApiVersion version;
    private final GraphQLObjectType.Builder query = GraphQLObjectType.newObject().name(QUERY);
    private final GraphQLObjectType.Builder mutation = GraphQLObjectType.newObject().name(MUTATION);
    private final GraphQLCodeRegistry.Builder fetchers = GraphQLCodeRegistry.newCodeRegistry();
    private final Set<String> names = new HashSet<>();
    private boolean hasMutations;

    GraphQlSchemaFactory(ApiVersion version) {
        this.version = version;
    }

    GraphQLSchema create() {
        if (version.resources().isEmpty()) {
            throw new IllegalStateException("The GraphQL module needs at least one resource in Application.apiResources()");
        }
        version.resources().forEach(this::addResource);
        return GraphQLSchema.newSchema()
                .query(query)
                .mutation(hasMutations ? mutation.build() : null)
                .codeRegistry(fetchers.build())
                .build();
    }

    private void addResource(ApiResourceDescription description) {
        String resource = description.name();
        String type = pascalCase(resource);
        String field = Character.toLowerCase(type.charAt(0)) + type.substring(1);

        GraphQLObjectType record = recordType(type, description);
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
        Predicate<ApiProperty> filterable = ApiProperty::filterable;
        if (description.properties().stream().anyMatch(filterable)) {
            list.argument(argument("filter", inputType(type + "Filter", description, filterable)));
        }
        addQuery(list, environment -> {
            Map<String, Object> filter = environment.getArgument("filter");
            return version.list(resource, filter != null ? filter : Map.of(), environment.getArgument("page"), environment.getArgument("size"));
        });
        addQuery(output(field + "ById", record).argument(id),
                environment -> version.get(resource, environment.getArgument("id")));

        Predicate<ApiProperty> writable = property -> !property.readOnly();
        boolean hasInput = description.properties().stream().anyMatch(writable);
        GraphQLArgument input = hasInput
                ? argument("input", GraphQLNonNull.nonNull(inputType(type + "Input", description, writable)))
                : null;
        if (hasInput && description.operations().contains(ApiOperation.CREATE)) {
            addMutation(output("create" + type, record).argument(input),
                    environment -> version.create(resource, environment.getArgument("input")));
        }
        if (hasInput && description.operations().contains(ApiOperation.UPDATE)) {
            addMutation(output("update" + type, record).argument(id).argument(input),
                    environment -> version.update(resource, environment.getArgument("id"), environment.getArgument("input")));
        }
        if (description.operations().contains(ApiOperation.DELETE)) {
            addMutation(output("delete" + type, Scalars.GraphQLID).argument(id), environment -> {
                version.delete(resource, environment.getArgument("id"));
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

    private GraphQLObjectType recordType(String name, ApiResourceDescription description) {
        GraphQLObjectType.Builder type = GraphQLObjectType.newObject().name(name)
                .field(output(ApiResourceDefinition.ID, GraphQLNonNull.nonNull(Scalars.GraphQLID)));
        description.properties().forEach(property -> type.field(output(property.name(),
                property.type() == ApiFieldType.SELECT_LIST ? GraphQLList.list(Scalars.GraphQLString) : scalar(property.type()))));
        return type.build();
    }

    private GraphQLInputObjectType inputType(String name, ApiResourceDescription description, Predicate<ApiProperty> included) {
        GraphQLInputObjectType.Builder type = GraphQLInputObjectType.newInputObject().name(name);
        description.properties().stream().filter(included).forEach(property -> type.field(field -> field
                .name(property.name())
                .type(property.type() == ApiFieldType.SELECT_LIST ? GraphQLList.list(Scalars.GraphQLString) : scalar(property.type()))));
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
