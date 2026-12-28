package com.github.appreciated.vortex_crud.api.graphql;

import com.github.appreciated.vortex_crud.core.service.api.ApiResourceService;
import graphql.ExecutionInput;
import graphql.GraphQL;
import graphql.analysis.MaxQueryComplexityInstrumentation;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Map;

@RestController
public class GraphQlController {

    static final String PATH = "/api/graphql";
    /** Enough for tools that load the whole schema, but stops requests that repeat queries many times. */
    private static final int MAX_COMPLEXITY = 500;

    private final GraphQL graphQl;
    private final JsonMapper json = JsonMapper.builder().enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS).build();

    public GraphQlController(ApiResourceService<?, ?, ?> resources) {
        graphQl = GraphQL.newGraphQL(new GraphQlSchemaFactory(resources).create())
                .defaultDataFetcherExceptionHandler(new GraphQlExceptionHandler())
                .instrumentation(new MaxQueryComplexityInstrumentation(MAX_COMPLEXITY))
                .build();
    }

    @PostMapping(path = PATH, consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    Map<String, Object> execute(@RequestBody byte[] body) {
        GraphQlRequest request = json.readValue(body, GraphQlRequest.class);
        ExecutionInput input = ExecutionInput.newExecutionInput()
                .query(request.query() != null ? request.query() : "")
                .operationName(request.operationName())
                .variables(request.variables() != null ? request.variables() : Map.of())
                .build();
        return graphQl.execute(input).toSpecification();
    }

    @ExceptionHandler
    ResponseEntity<Map<String, Object>> handle(JacksonException e) {
        return ResponseEntity.badRequest().body(Map.of("errors", List.of(Map.of("message", "The body must be a GraphQL request in JSON"))));
    }

    record GraphQlRequest(String query, String operationName, Map<String, Object> variables, Map<String, Object> extensions) {
    }
}
