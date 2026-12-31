package com.github.appreciated.vortex_forge.api.rest;

import com.github.appreciated.vortex_forge.core.config.model.ApiOperation;
import com.github.appreciated.vortex_forge.core.config.model.ApiVersions;
import com.github.appreciated.vortex_forge.core.service.api.ApiProperty;
import com.github.appreciated.vortex_forge.core.service.api.ApiResourceDefinition;
import com.github.appreciated.vortex_forge.core.service.api.ApiResourceDescription;
import com.github.appreciated.vortex_forge.core.service.api.ApiResourceService;
import com.github.appreciated.vortex_forge.core.service.api.ApiVersion;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Describes the published resources in the OpenAPI format. */
class OpenApiDocument {

    private static final Map<String, Object> ID = Map.of("type", List.of("integer", "string"));

    private final String serverUrl;
    private final Map<String, Object> paths = new LinkedHashMap<>();
    private final Map<String, Object> schemas = new LinkedHashMap<>();

    OpenApiDocument(String serverUrl) {
        this.serverUrl = serverUrl;
    }

    Map<String, Object> create(ApiVersion version) {
        schemas.put("Problem", object(Map.of(
                "status", Map.of("type", "integer"),
                "title", Map.of("type", "string"),
                "detail", Map.of("type", "string"),
                "errors", Map.of("type", "object", "description", "Messages by field name", "additionalProperties", Map.of("type", "string")))));
        // Marked as required, because generated clients would otherwise get the oldest version
        Map<String, Object> versionHeader = Map.of("name", ApiVersions.HEADER, "in", "header", "required", true,
                "schema", Map.of("type", "string", "enum", List.of(version.name())));
        version.resources().forEach(resource -> addResource(resource, versionHeader));
        return Map.of(
                "openapi", "3.1.0",
                "info", Map.of("title", "REST API", "version", version.name()),
                "servers", List.of(Map.of("url", serverUrl)),
                "security", List.of(Map.of("apiKey", List.of())),
                "paths", paths,
                "components", Map.of(
                        "securitySchemes", Map.of("apiKey", Map.of("type", "http", "scheme", "bearer")),
                        "schemas", schemas));
    }

    private void addResource(ApiResourceDescription description, Map<String, Object> versionHeader) {
        String name = description.name();
        Map<String, Object> record = new LinkedHashMap<>();
        record.put(ApiResourceDefinition.ID, ID);
        description.properties().forEach(property -> record.put(property.name(), schema(property, true)));
        schemas.put(name, object(record));

        Map<String, Object> collection = new LinkedHashMap<>();
        collection.put("parameters", List.of(versionHeader));
        collection.put("get", operation("list", name, listParameters(description), "200", object(Map.of(
                "items", Map.of("type", "array", "items", reference(name)),
                "page", Map.of("type", "integer"),
                "size", Map.of("type", "integer"),
                "total", Map.of("type", "integer")))));
        Map<String, Object> single = new LinkedHashMap<>();
        single.put("parameters", List.of(versionHeader,
                Map.of("name", "id", "in", "path", "required", true, "schema", Map.of("type", "string"))));
        single.put("get", operation("get", name, List.of(), "200", reference(name)));

        if (description.operations().contains(ApiOperation.CREATE) || description.operations().contains(ApiOperation.UPDATE)) {
            schemas.put(name + "-input", inputSchema(description));
        }
        if (description.operations().contains(ApiOperation.CREATE)) {
            Map<String, Object> create = operation("create", name, List.of(), "201", reference(name));
            create.put("requestBody", body(Map.of("allOf", List.of(reference(name + "-input"), Map.of("required", requiredFields(description))))));
            collection.put("post", create);
        }
        if (description.operations().contains(ApiOperation.UPDATE)) {
            Map<String, Object> update = operation("update", name, List.of(), "200", reference(name));
            update.put("description", "Changes the given fields and keeps all others.");
            update.put("requestBody", body(reference(name + "-input")));
            single.put("patch", update);
        }
        if (description.operations().contains(ApiOperation.DELETE)) {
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

    private List<Object> listParameters(ApiResourceDescription description) {
        List<Object> parameters = new ArrayList<>();
        parameters.add(query("page", Map.of("type", "integer", "minimum", 0, "default", 0)));
        parameters.add(query("size", Map.of("type", "integer", "minimum", 1, "maximum", ApiResourceService.MAX_PAGE_SIZE,
                "default", ApiResourceService.DEFAULT_PAGE_SIZE)));
        description.properties().stream()
                .filter(ApiProperty::filterable)
                .forEach(property -> parameters.add(query("filter." + property.name(), schema(property, false))));
        return parameters;
    }

    private Map<String, Object> inputSchema(ApiResourceDescription description) {
        Map<String, Object> properties = new LinkedHashMap<>();
        description.properties().stream()
                .filter(property -> !property.readOnly())
                .forEach(property -> properties.put(property.name(), schema(property, !property.required())));
        Map<String, Object> schema = object(properties);
        schema.put("additionalProperties", false);
        return schema;
    }

    private List<String> requiredFields(ApiResourceDescription description) {
        return description.properties().stream().filter(ApiProperty::required).map(ApiProperty::name).toList();
    }

    private Map<String, Object> schema(ApiProperty property, boolean nullable) {
        Map<String, Object> schema = new LinkedHashMap<>();
        List<String> types = new ArrayList<>(switch (property.type()) {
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
        switch (property.type()) {
            case DATE -> schema.put("format", "date");
            // Without a time zone, so it isn't the "date-time" format
            case DATE_TIME -> schema.put("examples", List.of("2026-01-31T13:45:00"));
            case SELECT -> {
                List<String> options = new ArrayList<>(property.options());
                if (nullable) {
                    options.add(null);
                }
                schema.put("enum", options);
            }
            case SELECT_LIST -> schema.put("items", Map.of("type", "string", "enum", property.options()));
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
