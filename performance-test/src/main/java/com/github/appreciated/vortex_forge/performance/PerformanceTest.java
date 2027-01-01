package com.github.appreciated.vortex_forge.performance;

import com.github.appreciated.vortex_forge.core.config.model.CalendarRoute;
import com.github.appreciated.vortex_forge.core.config.model.ApiOperation;
import com.github.appreciated.vortex_forge.core.config.model.Application;
import com.github.appreciated.vortex_forge.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_forge.core.config.model.RouteRendererMultipleChildren;
import com.github.appreciated.vortex_forge.core.config.model.RouteRendererSingleChild;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_forge.core.security.VortexRbacPermissionChecker;
import com.github.appreciated.vortex_forge.core.service.VortexConfigService;
import com.github.appreciated.vortex_forge.core.service.api.ApiProperty;
import com.github.appreciated.vortex_forge.core.service.api.ApiResourceDescription;
import com.github.appreciated.vortex_forge.core.service.api.ApiResourceService;
import com.github.appreciated.vortex_forge.test.OwnDatabase;
import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.PlaywrightException;
import com.microsoft.playwright.options.LoadState;
import io.opentelemetry.api.trace.SpanContext;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.util.ClassUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import jakarta.persistence.Table;
import javax.sql.DataSource;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Starts an example, reads from its configuration which pages, API resources and datastores it has, and measures all of them.
 */
@SuppressWarnings({"rawtypes", "unchecked"})
public class PerformanceTest {

    private static final int PAGE_SIZE = 50;
    /** Nothing contains it, so the database can't stop after the first page. */
    private static final String RARE_TEXT = "qzxj";
    private static final int PARALLEL_REQUESTS = 50;
    private static final int VISITS = 10;
    private static final int REPETITIONS = 10;
    /** Playwright waits until the network has been idle for this long. */
    private static final int NETWORK_IDLE_MILLIS = 500;

    private final Report report = new Report();
    private final Traces traces = new Traces(14318);
    private final HttpClient http = HttpClient.newHttpClient();
    private final JsonMapper json = new JsonMapper();
    private final ConfigurableApplicationContext context;
    private final Application<?, ?, ?> application;
    private final ReflectionService reflection;
    private final VortexRbacPermissionChecker checker;
    private final String url;
    private final String ownPage;
    private final LoggedErrors errors;
    private String username;
    private String apiKey;

    public static void main(String[] args) throws Exception {
        int status = 1;
        try {
            new PerformanceTest(args[3]).run(args[0], Path.of(args[1]), Arrays.stream(args[2].split(",")).map(Integer::valueOf).toList());
            status = 0;
        } catch (Throwable e) {
            e.printStackTrace();
        }
        System.exit(status);
    }

    /** @param ownPage path of a page that is not in the configuration, or empty */
    private PerformanceTest(String ownPage) throws Exception {
        this.ownPage = ownPage;
        var scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(SpringBootApplication.class));
        String main = scanner.findCandidateComponents("com.github.appreciated.vortex_forge").iterator().next().getBeanClassName();
        SpringApplication example = new SpringApplication(Class.forName(main));
        example.addInitializers(starting -> {
            if (starting.getEnvironment().getProperty("spring.datasource.url", "").startsWith("jdbc:postgresql:")) {
                new OwnDatabase().initialize(starting);
            }
        });
        // Tomcat remembers up to 10 MB of requested addresses, which would look like memory that pages keep
        context = example.run("--server.port=0", "--server.address=127.0.0.1", "--vaadin.launch-browser=false",
                "--spring.datasource.hikari.maximum-pool-size=10", "--server.tomcat.resource.allow-caching=false");
        errors = new LoggedErrors();
        application = context.getBean(VortexConfigService.class).configuration();
        reflection = context.getBean(ReflectionService.class);
        checker = context.getBeanProvider(VortexRbacPermissionChecker.class).getIfAvailable();
        url = "http://127.0.0.1:" + context.getEnvironment().getProperty("local.server.port") + "/";
    }

    private void run(String example, Path file, List<Integer> sizes) throws Exception {
        if (application.identityAndAccessManagement() != null) {
            username = SignIn.signIn(context, application);
            apiKey = SignIn.apiKey(context, application, username);
        }
        DataSource dataSource = context.getBean(DataSource.class);
        String database = DatabaseChecks.run(dataSource, report);
        String signedIn = username == null ? "Without sign-in" : "Signed in as " + username;
        boolean stopped = false;
        for (int size : sizes) {
            if (stopped) {
                break;
            }
            Map<String, Integer> rows = TestData.growTo(dataSource, size, calendars());
            boolean first = size == sizes.getFirst();
            report.size(size + " MB", rows);
            try {
                measureData();
                measureApi(first);
                measurePages(first);
            } catch (Exception | OutOfMemoryError e) {
                report.finding("The run", "stops with " + size + " MB: " + firstLine(e));
                stopped = true;
            }
            report.write(example, "Database: " + database + ". " + signedIn + ".", file);
        }
    }

    private void measureData() throws Exception {
        report.cases("Data access");
        for (Map.Entry<String, RouteRenderer<?, ?, ?>> entry : readableRoutes().entrySet()) {
            RouteRenderer route = entry.getValue();
            VortexDataStore store = route.dataStoreInstance();
            if (store == null) {
                continue;
            }
            List filters = route.filters() == null ? List.of() : route.filters();
            int count = store.countWhereFiltersEqual(filters);
            measure(entry.getKey() + ", count", REPETITIONS, trace -> store.countWhereFiltersEqual(filters));
            measure(entry.getKey() + ", first page", REPETITIONS, trace -> store.getRecordsFromTableWhereFiltersEqual(filters, 0, PAGE_SIZE));
            measure(entry.getKey() + ", last page", REPETITIONS,
                    trace -> store.getRecordsFromTableWhereFiltersEqual(filters, Math.max(0, count - PAGE_SIZE), PAGE_SIZE));
            if (route.searchField() != null) {
                measure(entry.getKey() + ", search", REPETITIONS,
                        trace -> store.getRecordsFromTableWhereColumnLikeAndFiltersEqual(route.searchField(), RARE_TEXT, filters, 0, PAGE_SIZE));
            }
        }
    }

    private void measureApi(boolean withCreation) throws Exception {
        boolean rest = ClassUtils.isPresent("com.github.appreciated.vortex_forge.api.rest.RestApiController", null);
        boolean graphQl = ClassUtils.isPresent("com.github.appreciated.vortex_forge.api.graphql.GraphQlController", null);
        if (application.apiResources().isEmpty() || !rest && !graphQl) {
            return;
        }
        List<ApiResourceDescription> resources = context.getBean(ApiResourceService.class).version(null).resources();
        report.cases("API");
        for (ApiResourceDescription resource : resources) {
            String path = "api/rest/" + resource.name();
            JsonNode page = json.readTree(send("GET", path, null).body());
            if (rest && page.has("total")) {
                int lastPage = Math.max(0, (page.get("total").asInt() - 1) / PAGE_SIZE);
                measure("GET " + resource.name(), REPETITIONS, trace -> successful("GET", path, null));
                measure("GET " + resource.name() + ", last page", REPETITIONS, trace -> successful("GET", path + "?page=" + lastPage, null));
                if (!page.get("items").isEmpty()) {
                    String id = page.get("items").get(0).get("id").asString();
                    measure("GET " + resource.name() + "/{id}", REPETITIONS, trace -> successful("GET", path + "/" + id, null));
                }
            }
            if (graphQl) {
                String fields = resource.properties().stream().map(ApiProperty::name).collect(Collectors.joining(" "));
                String query = json.writeValueAsString(Map.of("query", "{ " + camelCase(resource.name()) + " { total items { id " + fields + " } } }"));
                measure("GraphQL " + resource.name(), REPETITIONS, trace -> successful("POST", "api/graphql", query));
            }
        }
        if (rest && withCreation) {
            report.section("Parallel creation, " + PARALLEL_REQUESTS + " requests", "Resource", "Status codes");
            for (ApiResourceDescription resource : resources) {
                if (resource.operations().contains(ApiOperation.CREATE)) {
                    createInParallel(resource);
                }
            }
        }
    }

    /** Sends the values of an existing record. Texts and numbers get a suffix, because they could have to be unique. */
    private void createInParallel(ApiResourceDescription resource) throws Exception {
        String path = "api/rest/" + resource.name();
        JsonNode items = json.readTree(send("GET", path, null).body()).path("items");
        if (items.isEmpty()) {
            return;
        }
        List<Callable<HttpResponse<String>>> requests = IntStream.range(0, PARALLEL_REQUESTS).<Callable<HttpResponse<String>>>mapToObj(number -> () -> {
            Map<String, Object> values = new LinkedHashMap<>();
            for (ApiProperty property : resource.properties()) {
                JsonNode value = items.get(0).get(property.name());
                if (!property.readOnly() && value != null && !value.isNull()) {
                    values.put(property.name(), switch (property.type()) {
                        case TEXT -> value.asString().contains("@") ? number + value.asString() : value.asString() + " " + number;
                        case INTEGER -> 1_000_000 + number;
                        default -> value;
                    });
                }
            }
            return send("POST", path, json.writeValueAsString(values));
        }).toList();
        Map<Integer, Long> statuses = new TreeMap<>();
        String failure = "";
        try (var executor = Executors.newFixedThreadPool(8)) {
            for (var response : executor.invokeAll(requests)) {
                statuses.merge(response.get().statusCode(), 1L, Long::sum);
                if (response.get().statusCode() >= 300) {
                    failure = response.get().body();
                }
            }
        }
        errors.takeAll();
        report.row(resource.name(), statuses);
        if (!failure.isEmpty()) {
            report.finding("POST " + resource.name(), "parallel requests fail, by status code: " + statuses + ". For example: " + failure);
        }
    }

    private void measurePages(boolean withMemory) throws Exception {
        try (Playwright playwright = Playwright.create(); Browser browser = playwright.chromium().launch()) {
            BrowserContext session = browser.newContext(new Browser.NewContextOptions().setViewportSize(1600, 1000));
            signIn(session.newPage());

            report.cases("Pages");
            for (String path : pagePaths()) {
                // A page that failed could still be busy
                session.pages().forEach(Page::close);
                Page page = session.newPage();
                measure("/" + path, 3, trace -> {
                    session.setExtraHTTPHeaders(Map.of("traceparent", "00-" + trace.getTraceId() + "-" + trace.getSpanId() + "-01"));
                    page.navigate(url + path);
                    page.waitForLoadState(LoadState.NETWORKIDLE);
                }, NETWORK_IDLE_MILLIS);
            }
            session.setExtraHTTPHeaders(Map.of());
            session.pages().forEach(Page::close);
            Page page = session.newPage();
            page.navigate(url + readableRoutes().keySet().iterator().next());
            page.waitForLoadState(LoadState.NETWORKIDLE);
            if (withMemory) {
                measureMemory(page);
            }
        }
    }

    private void signIn(Page page) {
        page.navigate(url);
        page.waitForLoadState(LoadState.NETWORKIDLE);
        if (username == null) {
            return;
        }
        // The start page doesn't lead to the login if visitors may open it
        if (page.url().contains("login") || readableRoutes().values().stream().anyMatch(route -> route.defaultRoute() && route.publicAccess())) {
            page.navigate(url + "login");
            page.waitForLoadState(LoadState.NETWORKIDLE);
        }
        if (page.locator("vaadin-login-form").count() > 0) {
            page.locator("vaadin-login-form").evaluate(
                    "(form, user) => form.dispatchEvent(new CustomEvent('login', { detail: { username: user[0], password: user[1] } }))",
                    List.of(username, SignIn.PASSWORD));
        }
        page.waitForURL(address -> !address.contains("login"));
        page.waitForLoadState(LoadState.NETWORKIDLE);
    }

    /** All routes, and for lists the first record with its nested pages. */
    private List<String> pagePaths() {
        List<String> paths = new ArrayList<>();
        if (!ownPage.isEmpty()) {
            paths.add(ownPage);
        }
        readableRoutes().forEach((path, route) -> {
            paths.add(path);
            if (route instanceof RouteRendererSingleChild<?, ?, ?> list && list.form() != null && route.dataStoreInstance() != null) {
                List filters = route.filters() == null ? List.of() : route.filters();
                List records = ((VortexDataStore) route.dataStoreInstance()).getRecordsFromTableWhereFiltersEqual(filters, 0, 1);
                if (!records.isEmpty()) {
                    String record = path + "/" + reflection.getId(records.getFirst());
                    paths.add(record);
                    if (list.form() instanceof RouteRendererMultipleChildren<?, ?, ?> nested && nested.routes() != null) {
                        nested.routes().keySet().forEach(child -> paths.add(record + "/" + child));
                    }
                }
            }
        });
        return paths;
    }

    /** Changes between two pages of the menu in the same tab. What the server keeps then isn't released before the tab is closed. */
    private void measureMemory(Page page) throws InterruptedException {
        List<String> menu = page.locator("vaadin-side-nav-item").all().stream().filter(Locator::isVisible)
                .map(item -> (String) item.evaluate("item => item.path")).filter(path -> path != null && !path.isEmpty()).toList();
        if (menu.size() < 2) {
            return;
        }
        report.section("Memory", "Page", "KB kept per visit");
        for (String path : menu) {
            if (report.hasFailed("/" + path)) {
                continue;
            }
            String other = menu.getFirst().equals(path) ? menu.get(1) : menu.getFirst();
            try {
                visit(page, other, path, 2);
                long before = usedMemory();
                visit(page, other, path, VISITS);
                report.memory("/" + path, Math.max(0, (usedMemory() - before) / 1024 / VISITS));
            } catch (PlaywrightException e) {
                report.failed("/" + path, "can't be opened from the menu: " + firstLine(e));
                page.reload();
                page.waitForLoadState(LoadState.NETWORKIDLE);
            }
        }
    }

    private void visit(Page page, String other, String path, int times) {
        for (int i = 0; i < times; i++) {
            for (String target : List.of(path, other)) {
                page.locator("vaadin-side-nav-item[path=\"" + target + "\"]").first().click();
                page.waitForURL("**/" + target);
                page.waitForTimeout(250);
            }
        }
    }

    private static long usedMemory() throws InterruptedException {
        for (int i = 0; i < 3; i++) {
            System.gc();
            Thread.sleep(200);
        }
        return Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory();
    }

    private List<TestData.Calendar> calendars() {
        return readableRoutes().values().stream().filter(CalendarRoute.class::isInstance).map(route -> (CalendarRoute<?, ?, ?>) route)
                .map(route -> new TestData.Calendar(table(route), column(route.startDateField()), route.endDateField() == null ? null : column(route.endDateField())))
                .toList();
    }

    /** JPA names fields by their property. Fields of jOOQ have the table in their name. */
    private static String table(CalendarRoute<?, ?, ?> route) {
        if (route.startDateField() instanceof String) {
            return route.dataStoreInstance().getModelClass().getAnnotation(Table.class).name();
        }
        String[] names = route.startDateField().toString().replace("\"", "").split("\\.");
        return names[names.length - 2];
    }

    private static String column(Object field) {
        String name = field.toString().replace("\"", "");
        return name.substring(name.lastIndexOf('.') + 1).replaceAll("([a-z])([A-Z])", "$1_$2").toLowerCase();
    }

    private Map<String, RouteRenderer<?, ?, ?>> readableRoutes() {
        Map<String, RouteRenderer<?, ?, ?>> routes = new LinkedHashMap<>();
        application.routes().forEach((path, route) -> addReadable(routes, path, route));
        return routes;
    }

    private void addReadable(Map<String, RouteRenderer<?, ?, ?>> routes, String path, RouteRenderer<?, ?, ?> route) {
        if (checker != null && !checker.hasUserReadAccessToRoute(route)) {
            return;
        }
        routes.put(path, route);
        if (route instanceof RouteRendererMultipleChildren<?, ?, ?> submenu && submenu.routes() != null) {
            submenu.routes().forEach((child, childRoute) -> addReadable(routes, path + "/" + child, childRoute));
        }
    }

    private void measure(String name, int repetitions, Consumer<SpanContext> action) {
        measure(name, repetitions, action, 0);
    }

    /** The first run only warms up. The time is the median, the statements are those of the last run. */
    private void measure(String name, int repetitions, Consumer<SpanContext> action, double included) {
        if (report.hasFailed(name)) {
            return;
        }
        try {
            List<Traces.Statement> statements = List.of();
            double[] millis = new double[repetitions];
            for (int i = -1; i < repetitions; i++) {
                long start = System.nanoTime();
                long[] end = new long[1];
                statements = traces.of(trace -> {
                    action.accept(trace);
                    end[0] = System.nanoTime();
                });
                if (i >= 0) {
                    millis[i] = (end[0] - start) / 1e6 - included;
                }
            }
            Arrays.sort(millis);
            report.measured(name, millis[repetitions / 2], statements);
        } catch (Exception | OutOfMemoryError e) {
            report.failed(name, "fails: " + firstLine(e));
        }
        errors.takeAll().forEach(error -> report.finding(name, "logs an error: " + error));
    }

    private static String firstLine(Throwable failure) {
        return failure.getClass().getSimpleName() + " " + String.valueOf(failure.getMessage()).lines().findFirst().orElse("");
    }

    private void successful(String method, String path, String body) {
        HttpResponse<String> response = send(method, path, body);
        if (response.statusCode() >= 300 || response.body().startsWith("{\"errors\"")) {
            throw new IllegalStateException(response.statusCode() + " " + response.body());
        }
    }

    private HttpResponse<String> send(String method, String path, String body) {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(url + path)).header("Content-Type", "application/json")
                .method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
        if (apiKey != null) {
            request.header("Authorization", "Bearer " + apiKey);
        }
        try {
            return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
        } catch (IOException | InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String camelCase(String resource) {
        String[] parts = resource.split("-");
        return parts[0] + Arrays.stream(parts).skip(1)
                .map(part -> Character.toUpperCase(part.charAt(0)) + part.substring(1)).collect(Collectors.joining());
    }
}
