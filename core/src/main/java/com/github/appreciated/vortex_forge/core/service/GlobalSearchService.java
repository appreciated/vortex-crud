package com.github.appreciated.vortex_forge.core.service;

import java.util.Set;
import java.util.HashSet;
import com.github.appreciated.vortex_forge.core.config.model.Field;
import com.github.appreciated.vortex_forge.core.config.model.InternalFormElement;
import com.github.appreciated.vortex_forge.core.config.model.ListRoute;
import com.github.appreciated.vortex_forge.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_forge.core.config.model.SearchResult;
import com.github.appreciated.vortex_forge.core.config.model.SearchRoute;
import com.github.appreciated.vortex_forge.core.config.model.SearchTarget;
import com.github.appreciated.vortex_forge.core.config.model.Selects;
import com.github.appreciated.vortex_forge.core.config.model.fields.CheckboxField;
import com.github.appreciated.vortex_forge.core.config.model.fields.ImageField;
import com.github.appreciated.vortex_forge.core.config.model.fields.PasswordField;
import com.github.appreciated.vortex_forge.core.config.model.fields.SelectField;
import com.github.appreciated.vortex_forge.core.config.model.fields.SwitchField;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.github.appreciated.vortex_forge.core.entity.VortexDataStoreUtilStrategy;
import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_forge.core.security.VortexRbacPermissionChecker;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.functions.ReferenceFieldValueStrategy;
import com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.functions.ReferenceLabels;
import com.github.appreciated.vortex_forge.core.ui.factories.route.list.DefaultListColumnImplCallback;
import com.vaadin.flow.i18n.I18NProvider;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Finds records of several routes, and describes them so that users can tell them apart. */
@Slf4j
@Service
public class GlobalSearchService<ModelClass, FieldType, RepositoryType> {
    private static final int RESULTS_PER_ROUTE = 5;
    private static final int DEFAULT_DESCRIPTION_FIELDS = 2;

    private final VortexConfigService<ModelClass, FieldType, RepositoryType> configService;
    private final ReflectionService<FieldType> reflectionService;
    private final VortexRbacPermissionChecker<ModelClass, FieldType, RepositoryType> permissionChecker;
    private final ReferenceFieldValueStrategy references;
    private final VortexDataStoreUtilStrategy dataStoreUtil;

    public GlobalSearchService(
            VortexConfigService<ModelClass, FieldType, RepositoryType> configService,
            ReflectionService<FieldType> reflectionService,
            @Autowired(required = false) VortexRbacPermissionChecker<ModelClass, FieldType, RepositoryType> permissionChecker,
            ReferenceFieldValueStrategy references,
            VortexDataStoreUtilStrategy dataStoreUtil) {
        this.configService = configService;
        this.reflectionService = reflectionService;
        this.permissionChecker = permissionChecker;
        this.references = references;
        this.dataStoreUtil = dataStoreUtil;
    }

    /** Whether the search doesn't look for the text, because it would match almost everything. */
    public boolean isTooShort(String query, SearchRoute<ModelClass, FieldType, RepositoryType> searchRoute) {
        return query.strip().length() < searchRoute.minSearchLength();
    }

    /** Searches the routes of the search route, or all routes with a search field if it names none. */
    public List<SearchResult> search(String query, SearchRoute<ModelClass, FieldType, RepositoryType> searchRoute) {
        if (query == null || query.isBlank() || isTooShort(query, searchRoute)) {
            return List.of();
        }
        @SuppressWarnings("unchecked")
        var routes = (Map<String, RouteRenderer<ModelClass, FieldType, RepositoryType>>) (Map<?, ?>) configService.configuration().routes();
        List<SearchResult> results = new ArrayList<>();
        // Several pages can show the same record, which is found on the first of them
        Set<List<Object>> found = new HashSet<>();
        for (var target : targets(searchRoute, routes)) {
            routes.entrySet().stream().filter(entry -> entry.getValue() == target.route()).findFirst()
                    .ifPresent(entry -> search(query.strip(), entry.getKey(), target).stream()
                            .filter(result -> found.add(List.of(target.route().dataStoreInstance().newInstance().getClass(), result.id())))
                            .forEach(results::add));
        }
        return results;
    }

    private List<SearchTarget<ModelClass, FieldType, RepositoryType>> targets(
            SearchRoute<ModelClass, FieldType, RepositoryType> searchRoute, Map<String, RouteRenderer<ModelClass, FieldType, RepositoryType>> routes) {
        if (searchRoute.targets() != null && !searchRoute.targets().isEmpty()) {
            return searchRoute.targets();
        }
        boolean all = searchRoute.searchableRoutes() == null || searchRoute.searchableRoutes().isEmpty();
        return (all ? routes.values() : searchRoute.searchableRoutes()).stream()
                .map(route -> SearchTarget.<ModelClass, FieldType, RepositoryType>builder().route(route).build()).toList();
    }

    private List<SearchResult> search(String query, String path, SearchTarget<ModelClass, FieldType, RepositoryType> target) {
        var route = target.route();
        if (route.dataStoreConfig() == null || route.dataStoreInstance() == null || route.searchField() == null && target.search() == null) {
            return List.of();
        }
        if (permissionChecker != null && !permissionChecker.hasUserReadAccessToRoute(route)) {
            return List.of();
        }
        try {
            List<ModelClass> records = find(query, target);
            List<FieldType> titleFields = Stream.of(target.titleField(), route.titleField(), route.searchField()).filter(Objects::nonNull).toList();
            List<FieldType> descriptionFields = descriptionFields(target, titleFields);
            var labels = new ReferenceLabels<>(reflectionService, references, dataStoreUtil);
            Stream.concat(titleFields.stream(), descriptionFields.stream()).distinct()
                    .forEach(field -> labels.load(records, field, config(route, field)));
            return records.stream().map(result -> {
                Object id = reflectionService.getId(result);
                String title = titleFields.stream().map(field -> text(result, field, route, labels))
                        .filter(text -> !text.isBlank()).findFirst().orElse("#" + id);
                String description = descriptionFields.stream().map(field -> text(result, field, route, labels))
                        .filter(text -> !text.isBlank() && !text.equals(title)).collect(Collectors.joining(" · "));
                return new SearchResult(title, description, path, route.title(), id);
            }).toList();
        } catch (Exception e) {
            // The other routes still have results
            log.error("Error performing search for route: {}", route.title(), e);
            return List.of();
        }
    }

    private List<ModelClass> find(String query, SearchTarget<ModelClass, FieldType, RepositoryType> target) {
        VortexDataStore<FieldType, ModelClass> dataStore = target.route().dataStoreInstance();
        if (target.search() == null) {
            return dataStore.getRecordsFromTableWhereColumnLikeAndFiltersEqual(
                    target.route().searchField(), query, target.route().filters(), 0, RESULTS_PER_ROUTE);
        }
        List<?> ids = target.search().findIds(query, 0, RESULTS_PER_ROUTE);
        var records = ids.isEmpty() ? Map.<Object, ModelClass>of() : dataStore.getRecordsByIds(List.copyOf(ids));
        return ids.stream().map(id -> (ModelClass) records.get(id)).filter(Objects::nonNull).toList();
    }

    private List<FieldType> descriptionFields(SearchTarget<ModelClass, FieldType, RepositoryType> target, List<FieldType> titleFields) {
        if (target.descriptionFields() != null) {
            return target.descriptionFields();
        }
        if (!(target.route() instanceof ListRoute<ModelClass, FieldType, RepositoryType> list) || list.columns() == null) {
            return List.of();
        }
        return list.columns().stream().map(InternalFormElement::field)
                .filter(field -> !titleFields.contains(field) && isText(config(target.route(), field)))
                .limit(DEFAULT_DESCRIPTION_FIELDS).toList();
    }

    private static boolean isText(Field<?, ?, ?> config) {
        return !(config instanceof ImageField || config instanceof PasswordField || config instanceof CheckboxField || config instanceof SwitchField);
    }

    private Field<ModelClass, FieldType, RepositoryType> config(RouteRenderer<ModelClass, FieldType, RepositoryType> route, FieldType field) {
        return route.dataStoreConfig().fields() == null ? null : route.dataStoreConfig().fields().get(field);
    }

    private String text(ModelClass result, FieldType field, RouteRenderer<ModelClass, FieldType, RepositoryType> route, ReferenceLabels<FieldType> labels) {
        var config = config(route, field);
        Object value = labels.of(result, field, config);
        Selects selects = configService.configuration().selects();
        if (value != null && selects != null && config instanceof SelectField<?, ?, ?> select) {
            return selects.labelKey(select.values(), value).map(I18NProvider::translate).orElse(value.toString());
        }
        return String.valueOf(DefaultListColumnImplCallback.formatValue(value, config));
    }
}
