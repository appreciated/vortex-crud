package com.github.appreciated.vortex_forge.api.graphql;

import com.github.appreciated.vortex_forge.core.service.api.ApiResourceException;
import graphql.GraphqlErrorBuilder;
import graphql.execution.DataFetcherExceptionHandler;
import graphql.execution.DataFetcherExceptionHandlerParameters;
import graphql.execution.DataFetcherExceptionHandlerResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** Reports rejections with their code and field errors, and hides the details of unexpected failures. */
class GraphQlExceptionHandler implements DataFetcherExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GraphQlExceptionHandler.class);

    @Override
    public CompletableFuture<DataFetcherExceptionHandlerResult> handleException(DataFetcherExceptionHandlerParameters parameters) {
        var error = GraphqlErrorBuilder.newError(parameters.getDataFetchingEnvironment());
        if (parameters.getException() instanceof ApiResourceException e) {
            error.message("%s", e.getMessage())
                    .extensions(Map.of("code", e.code().name(), "fields", e.fieldErrors()));
        } else {
            log.error("API request failed", parameters.getException());
            error.message("The request failed").extensions(Map.of("code", "INTERNAL"));
        }
        return CompletableFuture.completedFuture(DataFetcherExceptionHandlerResult.newResult(error.build()).build());
    }
}
