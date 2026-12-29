package com.github.appreciated.vortex_crud.performance;

import com.sun.net.httpserver.HttpServer;
import io.opentelemetry.api.GlobalOpenTelemetry;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanContext;
import io.opentelemetry.context.Context;
import io.opentelemetry.context.Scope;
import io.opentelemetry.proto.collector.trace.v1.ExportTraceServiceRequest;
import io.opentelemetry.proto.common.v1.KeyValue;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Receives the traces of the OpenTelemetry agent in this process, so that no collector is needed.
 */
class Traces {

    record Statement(String sql, double millis) {
    }

    private static final Set<String> SQL_ATTRIBUTES = Set.of("db.statement", "db.query.text");
    /** The connection pool checks its connections with this statement. */
    private static final Set<String> IGNORED = Set.of("select ?", "select 1");

    private final List<io.opentelemetry.proto.trace.v1.Span> spans = new ArrayList<>();
    private String traceId = "";

    Traces(int port) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        server.createContext("/v1/traces", exchange -> {
            receive(ExportTraceServiceRequest.parseFrom(exchange.getRequestBody()));
            exchange.sendResponseHeaders(200, -1);
            exchange.close();
        });
        server.start();
    }

    /** Runs the action in its own trace and returns the SQL statements it led to, also those of its HTTP requests. */
    List<Statement> of(Consumer<SpanContext> action) throws InterruptedException {
        Span span = GlobalOpenTelemetry.getTracer("performance-test").spanBuilder("case").setParent(Context.root()).startSpan();
        synchronized (spans) {
            spans.clear();
            traceId = span.getSpanContext().getTraceId();
        }
        try (Scope ignored = span.makeCurrent()) {
            action.accept(span.getSpanContext());
        } finally {
            span.end();
        }
        return waitForStatements(span.getSpanContext().getSpanId());
    }

    private synchronized void receive(ExportTraceServiceRequest request) {
        synchronized (spans) {
            request.getResourceSpansList().stream()
                    .flatMap(resource -> resource.getScopeSpansList().stream())
                    .flatMap(scope -> scope.getSpansList().stream())
                    .filter(span -> traceId.equals(HexFormat.of().formatHex(span.getTraceId().toByteArray())))
                    .forEach(spans::add);
            spans.notifyAll();
        }
    }

    /** Spans arrive in the order they ended, so the one of the case is the last. */
    private List<Statement> waitForStatements(String spanId) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 10_000;
        synchronized (spans) {
            while (spans.stream().noneMatch(span -> spanId.equals(HexFormat.of().formatHex(span.getSpanId().toByteArray())))) {
                long remaining = deadline - System.currentTimeMillis();
                if (remaining <= 0) {
                    throw new IllegalStateException("The agent didn't send the trace");
                }
                spans.wait(remaining);
            }
            return spans.stream()
                    .flatMap(span -> span.getAttributesList().stream()
                            .filter(attribute -> SQL_ATTRIBUTES.contains(attribute.getKey()))
                            .map(KeyValue::getValue)
                            .map(sql -> new Statement(sql.getStringValue(), (span.getEndTimeUnixNano() - span.getStartTimeUnixNano()) / 1e6)))
                    .filter(statement -> !IGNORED.contains(statement.sql().toLowerCase()))
                    .toList();
        }
    }
}
