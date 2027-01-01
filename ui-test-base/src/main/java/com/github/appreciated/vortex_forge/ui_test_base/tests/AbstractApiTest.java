package com.github.appreciated.vortex_forge.ui_test_base.tests;

import com.github.appreciated.vortex_forge.security.core.service.ApiKey;
import com.github.appreciated.vortex_forge.test.ApiContract;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Runs the same REST and GraphQL requests against the jOOQ and the JPA example. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public abstract class AbstractApiTest {

    protected static final String ADMIN = "max@mustermann.de";
    private static final String VIEWER = "viewer@example.com";
    private static final String GUEST = "guest@example.com";
    private static final String PROJECTS = "/api/rest/projects";

    private static final String OLDEST = "2026-12-01";
    private static final String NEWEST = "2026-12-28";

    private String version = NEWEST;
    private final HttpClient client = HttpClient.newHttpClient();

    @Autowired
    private Environment environment;

    @Autowired
    private JdbcTemplate jdbc;

    @DynamicPropertySource
    static void useOwnDatabase(DynamicPropertyRegistry registry) throws IOException {
        Path database = Files.createTempDirectory("api-test").resolve("test.db");
        registry.add("spring.datasource.url", () -> "jdbc:sqlite:" + database);
    }

    @BeforeEach
    void addUsersAndKeys() {
        Map.of(VIEWER, "viewer", GUEST, "guest").forEach((user, role) -> {
            jdbc.update("insert or ignore into users (username, password_hash) select ?, password_hash from users where username = ?", user, ADMIN);
            jdbc.update("insert or ignore into user_roles (user_id, role_id) select u.id, r.id from users u, roles r where u.username = ? and r.name = ?", user, role);
        });
        for (String user : List.of(ADMIN, VIEWER, GUEST)) {
            jdbc.update("insert or ignore into user_api_key (user_id, title, key_hash, created_at) select id, 'Test', ?, '2026-01-01 00:00:00.000' from users where username = ?",
                    ApiKey.hash(user), user);
        }
    }

    @Test
    void createsChangesAndDeletesRecords() throws Exception {
        var created = rest("POST", PROJECTS, ADMIN, """
                {"name": "API project", "budget": 1234.56, "active": true, "tags": ["tag1"], "startDate": "2026-01-31"}""");
        assertEquals(201, created.statusCode(), created.body());
        String location = created.headers().firstValue("Location").orElseThrow();
        String path = URI.create(location).getPath();
        assertTrue(created.body().contains("1234.56"), created.body());
        assertEquals("2026-01-31", read(created, "$.startDate"));
        assertEquals(List.of("tag1"), read(created, "$.tags"));

        var updated = rest("PATCH", path, ADMIN, """
                {"name": "Renamed"}""");
        assertEquals(200, updated.statusCode(), updated.body());
        assertEquals("Renamed", read(updated, "$.name"));
        assertEquals(true, read(updated, "$.active"));

        assertEquals(204, rest("DELETE", path, ADMIN, null).statusCode());
        assertEquals(404, rest("GET", path, ADMIN, null).statusCode());

        String id = path.substring(path.lastIndexOf('/') + 1);
        assertEquals(List.of("CREATED 1 Test", "UPDATED 1 Test", "DELETED 1 Test"), jdbc.queryForList(
                "select type || ' ' || user_id || ' ' || api_key from change_log where table_name = 'projects' and record_id = ? order by id", String.class, id));
        assertEquals(1, jdbc.queryForObject("select count(*) from projects where id = ? and deleted_at is not null", Integer.class, id), "in the trash");
    }

    @Test
    void readsPagesAndFilters() throws Exception {
        var page = rest("GET", PROJECTS + "?size=2&page=1", VIEWER, null);
        assertEquals(200, page.statusCode(), page.body());
        assertEquals(List.of(3, 4), read(page, "$.items[*].id"));
        assertTrue((int) read(page, "$.total") > 4);

        var filtered = rest("GET", PROJECTS + "?filter.name=Project%20Alpha", VIEWER, null);
        assertEquals(List.of("Project Alpha"), read(filtered, "$.items[*].name"));
        assertEquals(1, (int) read(filtered, "$.total"));

        var tasks = rest("GET", "/api/rest/tasks?filter.status=CLOSED&filter.assignedTo=2", VIEWER, null);
        assertEquals(List.of(2, 2), read(tasks, "$.items[*].assignedTo"), tasks.body());
    }

    @Test
    void rejectsInvalidRequests() throws Exception {
        var invalid = rest("POST", PROJECTS, ADMIN, """
                {"startDate": "soon", "tags": ["unknown"], "id": 7, "createdAt": "2026-01-01T00:00:00"}""");
        assertEquals(400, invalid.statusCode(), invalid.body());
        Map<String, String> errors = read(invalid, "$.errors");
        assertTrue(errors.keySet().containsAll(List.of("startDate", "tags", "id", "createdAt")), invalid.body());

        assertEquals(400, rest("POST", PROJECTS, ADMIN, "[1]").statusCode());
        assertEquals(400, rest("GET", PROJECTS + "?size=1000", ADMIN, null).statusCode());
        assertEquals(400, rest("GET", PROJECTS + "?size=many", ADMIN, null).statusCode());
        assertEquals(400, rest("GET", PROJECTS + "?filter.createdAt=x", ADMIN, null).statusCode());
        assertEquals(404, rest("GET", PROJECTS + "/none", ADMIN, null).statusCode());
        assertEquals(404, rest("GET", "/api/rest/users", ADMIN, null).statusCode());
        assertEquals(405, rest("DELETE", "/api/rest/tasks/1", ADMIN, null).statusCode());
        assertEquals(415, send("POST", PROJECTS, ADMIN, "name=x", "application/x-www-form-urlencoded").statusCode());
    }

    @Test
    void appliesLoginAndRoles() throws Exception {
        assertEquals(401, rest("GET", PROJECTS, null, null).statusCode());
        assertEquals(401, rest("GET", PROJECTS, "nobody", null).statusCode());
        assertEquals(401, rest("GET", "/api/graphql/schema.graphqls", null, null).statusCode());
        assertEquals(401, graphQl(null, "{ projects { total } }").statusCode());
        assertEquals(401, statusWithPassword(), "Passwords only work in the login view");
        assertEquals(403, rest("GET", PROJECTS, GUEST, null).statusCode());

        assertEquals(200, rest("GET", PROJECTS + "/1", VIEWER, null).statusCode());
        assertEquals(403, rest("POST", PROJECTS, VIEWER, "{\"name\": \"No\"}").statusCode());
        assertEquals(403, rest("DELETE", PROJECTS + "/1", VIEWER, null).statusCode());
        assertFalse(rest("GET", PROJECTS, ADMIN, null).headers().firstValue("Set-Cookie").isPresent(), "No session");
    }

    @Test
    void describesPublishedResourcesAsOpenApi() throws Exception {
        assertEquals(401, rest("GET", "/api/rest/openapi.json", null, null).statusCode());

        var document = rest("GET", "/api/rest/openapi.json", VIEWER, null);
        assertEquals(200, document.statusCode(), document.body());
        Map<String, Object> paths = read(document, "$.paths");
        assertEquals(Set.of("/projects", "/projects/{id}", "/tasks", "/tasks/{id}"), paths.keySet());
        assertEquals(Set.of("get", "parameters"), ((Map<?, ?>) paths.get("/tasks/{id}")).keySet(), "Tasks are read-only");
        assertTrue(((List<?>) read(document, "$.components.schemas.tasks.properties.status.enum")).contains("CLOSED"));
        assertFalse(document.body().contains("password"));
    }

    @Test
    void servesGraphQl() throws Exception {
        var query = graphQl(VIEWER, "{ projects(size: 1, filter: {name: \"Project Alpha\"}) { total items { id name budget } } tasksById(id: 2) { status assignedTo } }");
        assertEquals(200, query.statusCode(), query.body());
        assertEquals(List.of("Project Alpha"), read(query, "$.data.projects.items[*].name"), query.body());
        assertEquals("CLOSED", read(query, "$.data.tasksById.status"));

        assertEquals(1, (int) read(graphQl(VIEWER, "{ projects(size: 1, filter: null) { page items { id } } }"), "$.data.projects.items.length()"));

        var created = graphQl(ADMIN, "mutation { createProjects(input: {name: \"GraphQL\", budget: 0.10, tags: [\"tag2\"]}) { id tags } }");
        String id = read(created, "$.data.createProjects.id");
        assertEquals("Renamed", read(graphQl(ADMIN, "mutation { updateProjects(id: " + id + ", input: {name: \"Renamed\"}) { name } }"), "$.data.updateProjects.name"));
        assertEquals(id, read(graphQl(ADMIN, "mutation { deleteProjects(id: " + id + ") }"), "$.data.deleteProjects"));

        var forbidden = graphQl(VIEWER, "mutation { deleteProjects(id: 1) }");
        assertEquals("FORBIDDEN", read(forbidden, "$.errors[0].extensions.code"), forbidden.body());
        var invalid = graphQl(ADMIN, "mutation { createProjects(input: {name: \"X\", startDate: \"soon\"}) { id } }");
        assertEquals("INVALID", read(invalid, "$.errors[0].extensions.code"), invalid.body());
        assertTrue(invalid.body().contains("startDate"));

        String repeated = "{ " + "a%1$s: projects { items { id name description budget } } ".repeat(100) + "}";
        for (int i = 0; i < 100; i++) {
            repeated = repeated.replaceFirst("a%1\\$s", "a" + i);
        }
        assertTrue(graphQl(VIEWER, repeated).body().contains("complexity"), "Repeated queries are limited");
    }

    private HttpResponse<String> graphQl(String user, String query) throws Exception {
        return rest("POST", "/api/graphql", user, "{\"query\": \"" + query.replace("\"", "\\\"") + "\"}");
    }

    @Test
    void oldClientsKeepWorking() throws Exception {
        for (String old : Arrays.asList(OLDEST, null)) {
            version = old;
            var tasks = rest("GET", "/api/rest/tasks?filter.status=CLOSED&filter.assignee=2", VIEWER, null);
            assertEquals(List.of(2, 2), read(tasks, "$.items[*].assignee"), tasks.body());
            assertEquals(400, rest("GET", "/api/rest/tasks?filter.assignedTo=2", VIEWER, null).statusCode());
            assertEquals("2", read(graphQl(VIEWER, "{ tasks(filter: {assignee: 2}, size: 1) { items { assignee } } }"), "$.data.tasks.items[0].assignee"));
        }
        version = "1999-01-01";
        assertEquals(400, rest("GET", "/api/rest/tasks", VIEWER, null).statusCode());
        assertEquals(400, graphQl(VIEWER, "{ tasks { total } }").statusCode());
    }

    @Test
    void apiOnlyChangesOnPurpose() throws Exception {
        for (String published : List.of(OLDEST, NEWEST)) {
            version = published;
            Path directory = Path.of("src/test/api", published);
            ApiContract.verifyJson(directory.resolve("openapi.json"), rest("GET", "/api/rest/openapi.json", VIEWER, null).body());
            ApiContract.verify(directory.resolve("schema.graphqls"), rest("GET", "/api/graphql/schema.graphqls", VIEWER, null).body());
        }
    }

    protected HttpResponse<String> rest(String method, String path, String user, String body) throws Exception {
        return send(method, path, user, body, "application/json");
    }

    private HttpResponse<String> send(String method, String path, String user, String body, String contentType) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + environment.getProperty("local.server.port") + path))
                .method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body))
                .header("Content-Type", contentType);
        if (version != null) {
            request.header("Api-Version", version);
        }
        if (user != null) {
            request.header("Authorization", "Bearer " + user);
        }
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private int statusWithPassword() throws Exception {
        String credentials = Base64.getEncoder().encodeToString((ADMIN + ":password").getBytes());
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + environment.getProperty("local.server.port") + PROJECTS))
                .header("Authorization", "Basic " + credentials).build();
        return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    protected <T> T read(HttpResponse<String> response, String path) {
        return JsonPath.read(response.body(), path);
    }
}
