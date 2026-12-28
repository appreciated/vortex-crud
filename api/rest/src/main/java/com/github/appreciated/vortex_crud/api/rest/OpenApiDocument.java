package com.github.appreciated.vortex_crud.api.rest;

import com.github.appreciated.vortex_crud.core.config.model.ApiOperation;
import com.github.appreciated.vortex_crud.core.service.api.ApiAttribute;
import com.github.appreciated.vortex_crud.core.service.api.ApiFieldType;
import com.github.appreciated.vortex_crud.core.service.api.ApiResourceDefinition;
import com.github.appreciated.vortex_crud.core.service.api.ApiResourceService;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/** Describes the published resources in the OpenAPI format. */
class OpenApiDocument {

    private static final Map<String, Object> ID = Map.of("type", List.of("integer", "string"));

    private final String serverUrl;
    private final Map<String, Object> paths = new LinkedHashMap<>();
    private final Map<String, Object> schemas = new LinkedHashMap<>();

    OpenApiDocument(String serverUrl) {
        this.serverUrl = serverUrl;
    }

    Map<String, Object> create(Collection<? extends ApiResourceDefinition<?, ?, ?>> definitions) {
        schemas.put("Problem", object(Map.of(
                "status", Map.of("type", "integer"),
                "title", Map.of("type", "string"),
                "detail", Map.of("type", "string"),
                "errors", Map.of("type", "object", "description", "Messages by field name", "additionalProperties", Map.of("type", "string")))));
        definitions.forEach(this::addResource);
        return Map.of(
                "openapi", "3.1.0",
                "info", Map.of("title", "REST API", "version", "1.0.0"),
                "servers", List.of(Map.of("url", serverUrl)),
                "security", List.of(Map.of("basic", List.of())),
                "paths", paths,
                "components", Map.of(
                        "securitySchemes", Map.of("basic", Map.of("type", "http", "scheme", "basic")),
                        "schemas", schemas));
    }

    private void addResource(ApiResourceDefinition<?, ?, ?> definition) {
        String name = definition.name();
        Map<String, Object> record = new LinkedHashMap<>();
        record.put(ApiResourceDefinition.ID, ID);
        definition.attributes().forEach(attribute -> record.put(attribute.name(), schema(attribute, true)));
        schemas.put(name, object(record));

        Map<String, Object> collection = new LinkedHashMap<>();
        collection.put("get", operation("list", name, listParameters(definition), "200", object(Map.of(
                "items", Map.of("type", "array", "items", reference(name)),
                "page", Map.of("type", "integer"),
                "size", Map.of("type", "integer"),
                "total", Map.of("type", "integer")))));
        Map<String, Object> single = new LinkedHashMap<>();
        single.put("parameters", List.of(Map.of("name", "id", "in", "path", "required", true, "schema", Map.of("type", "string"))));
        single.put("get", operation("get", name, List.of(), "200", reference(name)));

        if (definition.operations().contains(ApiOperation.CREATE) || definition.operations().contains(ApiOperation.UPDATE)) {
            schemas.put(name + "-input", inputSchema(definition));
        }
        if (definition.operations().contains(ApiOperation.CREATE)) {
            Map<String, Object> create = operation("create", name, List.of(), "201", reference(name));
            create.put("requestBody", body(Map.of("allOf", List.of(reference(name + "-input"), Map.of("required", requiredFields(definition))))));
            collection.put("post", create);
        }
        if (definition.operations().contains(ApiOperation.UPDATE)) {
            Map<String, Object> update = operation("update", name, List.of(), "200", reference(name));
            update.put("description", "Changes the given fields and keeps all others.");
            update.put("requestBody", body(reference(name + "-input")));
            single.put("patch", update);
        }
        if (definition.operations().contains(ApiOperation.DELETE)) {
            single.put("delete", operation("delete", name, List.of(), "204", null));
        }
        paths.put("/" + name, collection);
        paths.put("/" + name + "/{id}", single);
    }

    private Map<String, Object> operation(String action, String resource, List<Object> parameters, String status, Map<String, Object> result) {
        Map<String, Object> success = result == null
                ? Map.of("description", "Success")
                : Map.of("description", "Success", "content", Map.of("application/json", Map.of("schema", result)));
        Map<String, Object> operation = new LinkedHashMap<>();
        operation.put("operationId", action + "-" + resource);
        operation.put("tags", List.of(resource));
        operation.put("parameters", parameters);
        operation.put("responses", Map.of(
                status, success,
                "401", Map.of("description", "Not signed in"),
                "default", Map.of("description", "Rejected",
                        "content", Map.of("application/problem+json", Map.of("schema", reference("Problem"))))));
        return operation;
    }

    private List<Object> listParameters(ApiResourceDefinition<?, ?, ?> definition) {
        List<Object> parameters = new ArrayList<>();
        parameters.add(query("page", Map.of("type", "integer", "minimum", 0, "default", 0)));
        parameters.add(query("size", Map.of("type", "integer", "minimum", 1, "maximum", ApiResourceService.MAX_PAGE_SIZE,
                "default", ApiResourceService.DEFAULT_PAGE_SIZE)));
        definition.attributes().stream()
                .filter(attribute -> attribute.type() != ApiFieldType.SELECT_LIST && attribute.type() != ApiFieldType.FILE)
                .forEach(attribute -> parameters.add(query("filter." + attribute.name(), schema(attribute, false))));
        return parameters;
    }

    private Map<String, Object> inputSchema(ApiResourceDefinition<?, ?, ?> definition) {
        Map<String, Object> properties = new LinkedHashMap<>();
        definition.attributes().stream()
                .filter(attribute -> !attribute.readOnly())
                .forEach(attribute -> properties.put(attribute.name(), schema(attribute, !attribute.field().required())));
        Map<String, Object> schema = object(properties);
        schema.put("additionalProperties", false);
        return schema;
    }

    private List<String> requiredFields(ApiResourceDefinition<?, ?, ?> definition) {
        Predicate<ApiAttribute<?, ?, ?>> required = attribute -> attribute.field().required() && !attribute.readOnly();
        return definition.attributes().stream().filter(required).map(ApiAttribute::name).toList();
    }

    private Map<String, Object> schema(ApiAttribute<?, ?, ?> attribute, boolean nullable) {
        Map<String, Object> schema = new LinkedHashMap<>();
        List<String> types = new ArrayList<>(switch (attribute.type()) {
            case ID, REFERENCE -> List.of("integer", "string");
            case INTEGER -> List.of("integer");
            case DOUBLE, DECIMAL -> List.of("number");
            case BOOLEAN -> List.of("boolean");
            case SELECT_LIST -> List.of("array");
            case TEXT, DATE, DATE_TIME, SELECT, FILE -> List.of("string");
        });
        if (nullable) {
            types.add("null");
        }
        schema.put("type", types);
        switch (attribute.type()) {
            case DATE -> schema.put("format", "date");
            // Without a time zone, so it isn't the "date-time" format
            case DATE_TIME -> schema.put("examples", List.of("2026-01-31T13:45:00"));
            case SELECT -> {
                List<String> options = new ArrayList<>(attribute.options());
                if (nullable) {
                    options.add(null);
                }
                schema.put("enum", options);
            }
            case SELECT_LIST -> schema.put("items", Map.of("type", "string", "enum", attribute.options()));
            default -> {
            }
        }
        return schema;
    }

    private Map<String, Object> object(Map<String, Object> properties) {
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("properties", properties);
        return schema;
    }

    private Map<String, Object> query(String name, Map<String, Object> schema) {
        return Map.of("name", name, "in", "query", "schema", schema);
    }

    private Map<String, Object> body(Map<String, Object> schema) {
        return Map.of("required", true, "content", Map.of("application/json", Map.of("schema", schema)));
    }

    private Map<String, Object> reference(String schema) {
        return Map.of("$ref", "#/components/schemas/" + schema);
    }
}
