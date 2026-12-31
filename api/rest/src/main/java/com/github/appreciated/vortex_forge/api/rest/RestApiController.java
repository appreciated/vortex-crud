package com.github.appreciated.vortex_forge.api.rest;

import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import com.github.appreciated.vortex_forge.core.config.model.ApiVersions;
import com.github.appreciated.vortex_forge.core.service.api.ApiPage;
import com.github.appreciated.vortex_forge.core.service.api.ApiResourceDefinition;
import com.github.appreciated.vortex_forge.core.service.api.ApiResourceException;
import com.github.appreciated.vortex_forge.core.service.api.ApiResourceService;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;

/** Serves the published resources as JSON. Filters are query parameters such as {@code filter.name=Alpha}. */
@RestController
@RequestMapping(path = RestApiController.PATH, produces = MediaType.APPLICATION_JSON_VALUE)
public class RestApiController {

    static final String PATH = "/api/rest";
    private static final String FILTER_PREFIX = "filter.";
    private static final Logger log = LoggerFactory.getLogger(RestApiController.class);

    private final ApiResourceService<?, ?, ?> resources;
    private final JsonMapper json = JsonMapper.builder().enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS).build();

    public RestApiController(ApiResourceService<?, ?, ?> resources) {
        this.resources = resources;
    }

    @GetMapping("/openapi.json")
    Map<String, Object> openApi(@RequestHeader(name = ApiVersions.HEADER, required = false) String version, HttpServletRequest request) {
        return new OpenApiDocument(request.getContextPath() + PATH).create(resources.version(version));
    }

    @GetMapping("/{resource}")
    ApiPage list(@RequestHeader(name = ApiVersions.HEADER, required = false) String version,
                 @PathVariable String resource,
                 @RequestParam(defaultValue = "0") int page,
                 @RequestParam(defaultValue = "" + ApiResourceService.DEFAULT_PAGE_SIZE) int size,
                 @RequestParam Map<String, String> parameters) {
        Map<String, String> filters = new LinkedHashMap<>();
        parameters.forEach((name, value) -> {
            if (name.startsWith(FILTER_PREFIX)) {
                filters.put(name.substring(FILTER_PREFIX.length()), value);
            }
        });
        return resources.version(version).list(resource, filters, page, size);
    }

    @GetMapping("/{resource}/{id}")
    Map<String, Object> get(@RequestHeader(name = ApiVersions.HEADER, required = false) String version, @PathVariable String resource, @PathVariable String id) {
        return resources.version(version).get(resource, id);
    }

    @PostMapping(path = "/{resource}", consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<Map<String, Object>> create(@RequestHeader(name = ApiVersions.HEADER, required = false) String version, @PathVariable String resource, @RequestBody byte[] body) {
        Map<String, Object> created = resources.version(version).create(resource, parse(body));
        URI location = ServletUriComponentsBuilder.fromCurrentRequestUri()
                .pathSegment(String.valueOf(created.get(ApiResourceDefinition.ID))).build().toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PatchMapping(path = "/{resource}/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    Map<String, Object> update(@RequestHeader(name = ApiVersions.HEADER, required = false) String version, @PathVariable String resource, @PathVariable String id, @RequestBody byte[] body) {
        return resources.version(version).update(resource, id, parse(body));
    }

    @DeleteMapping("/{resource}/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@RequestHeader(name = ApiVersions.HEADER, required = false) String version, @PathVariable String resource, @PathVariable String id) {
        resources.version(version).delete(resource, id);
    }

    private Map<String, Object> parse(byte[] body) {
        Map<String, Object> values = json.readValue(body, new TypeReference<>() {
        });
        return values != null ? values : Map.of();
    }

    @ExceptionHandler
    ResponseEntity<ProblemDetail> handle(ApiResourceException e) {
        HttpStatus status = switch (e.code()) {
            case NOT_FOUND -> HttpStatus.NOT_FOUND;
            case FORBIDDEN -> HttpStatus.FORBIDDEN;
            case UNSUPPORTED -> HttpStatus.METHOD_NOT_ALLOWED;
            case INVALID -> HttpStatus.BAD_REQUEST;
            case CONFLICT -> HttpStatus.CONFLICT;
        };
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, e.getMessage());
        if (!e.fieldErrors().isEmpty()) {
            problem.setProperty("errors", e.fieldErrors());
        }
        return respond(problem);
    }

    @ExceptionHandler
    ResponseEntity<ProblemDetail> handle(JacksonException e) {
        return respond(ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "The body must be a JSON object"));
    }

    @ExceptionHandler
    ResponseEntity<ProblemDetail> handle(MethodArgumentTypeMismatchException e) {
        return respond(ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Invalid value for '" + e.getName() + "'"));
    }

    @ExceptionHandler
    ResponseEntity<ProblemDetail> handle(Exception e) {
        if (e instanceof ErrorResponse response) {
            return respond(response.getBody());
        }
        log.error("API request failed", e);
        return respond(ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, "The request failed"));
    }

    private ResponseEntity<ProblemDetail> respond(ProblemDetail problem) {
        return ResponseEntity.status(problem.getStatus()).contentType(MediaType.APPLICATION_PROBLEM_JSON).body(problem);
    }
}
