package com.github.appreciated.vortex_crud.demo.devplatform;

import com.github.appreciated.vortex_crud.ui_test_base.ApiContract;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ApiTest {

    private static final String MAX = "max@mustermann.de:mergeyard-demo-key-max";
    private static final String ERIKA = "erika@musterfrau.de:mergeyard-demo-key-erika";

    @LocalServerPort
    private int port;

    @DynamicPropertySource
    static void useOwnDatabase(DynamicPropertyRegistry registry) throws IOException {
        Path database = Files.createTempDirectory("api-test").resolve("test.db");
        registry.add("spring.datasource.url", () -> "jdbc:sqlite:" + database);
    }

    @Test
    void keysOnlyWorkForTheirOwner() throws Exception {
        assertEquals(200, send("GET", "/api/rest/repositories", MAX, null).statusCode());
        assertEquals(200, send("GET", "/api/rest/repositories", ERIKA, null).statusCode());
        assertEquals(200, send("GET", "/api/rest/repositories", "max@mustermann.de:password", null).statusCode());

        assertEquals(401, send("GET", "/api/rest/repositories", "max@mustermann.de:mergeyard-demo-key-erika", null).statusCode());
        assertEquals(401, send("GET", "/api/rest/repositories", "max@mustermann.de:unknown", null).statusCode());
    }

    @Test
    void createsIssuesAndFollowsTheirWorkflow() throws Exception {
        var created = send("POST", "/api/rest/issues", ERIKA, "{\"repository\": 1, \"title\": \"From the API\"}");
        assertEquals(201, created.statusCode(), created.body());
        assertEquals("OPEN", JsonPath.read(created.body(), "$.state"));
        assertEquals(2, (int) JsonPath.read(created.body(), "$.author"));
        String issue = "/api/rest/issues/" + JsonPath.read(created.body(), "$.id");

        assertEquals(200, send("PATCH", issue, ERIKA, "{\"state\": \"CLOSED\"}").statusCode());
        assertEquals(400, send("PATCH", issue, ERIKA, "{\"state\": \"IN_PROGRESS\"}").statusCode(), "Closed issues have to be reopened first");
    }

    @Test
    void servesGraphQl() throws Exception {
        var issues = send("POST", "/api/graphql", MAX, "{\"query\": \"{ issues(filter: {repository: 1}, size: 1) { items { number title } } }\"}");
        assertEquals(200, issues.statusCode(), issues.body());
        assertEquals("Sample issue", JsonPath.read(issues.body(), "$.data.issues.items[0].title"), issues.body());
    }

    @Test
    void apiOnlyChangesOnPurpose() throws Exception {
        Path directory = Path.of("src/test/api/2026-12-28");
        ApiContract.verifyJson(directory.resolve("openapi.json"), send("GET", "/api/rest/openapi.json", MAX, null).body());
        ApiContract.verify(directory.resolve("schema.graphqls"), send("GET", "/api/graphql/schema.graphqls", MAX, null).body());
    }

    private HttpResponse<String> send(String method, String path, String credentials, String body) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body))
                .header("Content-Type", "application/json")
                .header("Authorization", "Basic " + Base64.getEncoder().encodeToString(credentials.getBytes()))
                .build();
        return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
    }
}
