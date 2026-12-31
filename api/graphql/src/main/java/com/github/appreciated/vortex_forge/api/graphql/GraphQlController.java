package com.github.appreciated.vortex_forge.api.graphql;

import com.github.appreciated.vortex_forge.core.config.model.ApiVersions;
import com.github.appreciated.vortex_forge.core.service.api.ApiResourceException;
import com.github.appreciated.vortex_forge.core.service.api.ApiResourceService;
import graphql.ExecutionInput;
import graphql.GraphQL;
import graphql.analysis.MaxQueryComplexityInstrumentation;
import graphql.schema.idl.SchemaPrinter;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
public class GraphQlController {

    static final String PATH = "/api/graphql";
    /** Enough for tools that load the whole schema, but stops requests that repeat queries many times. */
    private static final int MAX_COMPLEXITY = 500;

    private final ApiResourceService<?, ?, ?> resources;
    private final Map<String, GraphQL> byVersion = new HashMap<>();
    private final JsonMapper json = JsonMapper.builder().enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS).build();

    public GraphQlController(ApiResourceService<?, ?, ?> resources) {
        this.resources = resources;
        resources.versions().forEach(version -> byVersion.put(version.name(), GraphQL.newGraphQL(new GraphQlSchemaFactory(version).create())
                .defaultDataFetcherExceptionHandler(new GraphQlExceptionHandler())
                .instrumentation(new MaxQueryComplexityInstrumentation(MAX_COMPLEXITY))
                .build()));
    }

    @GetMapping(path = PATH + "/schema.graphqls", produces = MediaType.TEXT_PLAIN_VALUE)
    String schema(@RequestHeader(name = ApiVersions.HEADER, required = false) String version) {
        return new SchemaPrinter().print(graphQl(version).getGraphQLSchema());
    }

    @PostMapping(path = PATH, consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    Map<String, Object> execute(@RequestHeader(name = ApiVersions.HEADER, required = false) String version, @RequestBody byte[] body) {
        GraphQlRequest request = json.readValue(body, GraphQlRequest.class);
        ExecutionInput input = ExecutionInput.newExecutionInput()
                .query(request.query() != null ? request.query() : "")
                .operationName(request.operationName())
                .variables(request.variables() != null ? request.variables() : Map.of())
                .build();
        return graphQl(version).execute(input).toSpecification();
    }

    private GraphQL graphQl(String version) {
        return byVersion.get(resources.version(version).name());
    }

    @ExceptionHandler
    ResponseEntity<Map<String, Object>> handle(ApiResourceException e) {
        return ResponseEntity.badRequest().body(Map.of("errors", List.of(Map.of("message", e.getMessage(), "extensions", Map.of("code", e.code().name())))));
    }

    @ExceptionHandler
    ResponseEntity<Map<String, Object>> handle(JacksonException e) {
        return ResponseEntity.badRequest().body(Map.of("errors", List.of(Map.of("message", "The body must be a GraphQL request in JSON"))));
    }

    record GraphQlRequest(String query, String operationName, Map<String, Object> variables, Map<String, Object> extensions) {
    }
}
