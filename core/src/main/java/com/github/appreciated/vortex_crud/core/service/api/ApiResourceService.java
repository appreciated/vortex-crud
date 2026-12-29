package com.github.appreciated.vortex_crud.core.service.api;

import com.github.appreciated.vortex_crud.core.config.model.ApiOperation;
import com.github.appreciated.vortex_crud.core.config.model.RouteFilter;
import com.github.appreciated.vortex_crud.core.config.model.StaticRouteFilter;
import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudTransactions;
import com.github.appreciated.vortex_crud.core.security.VortexCrudRbacPermissionChecker.FieldAccessLevel;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.core.service.api.ApiResourceException.Code;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Reads and writes published resources for API modules. Roles, record filters, field rules, hooks and workflows are
 * applied here, because API clients bypass the views that otherwise take care of them.
 */
@Service
public class ApiResourceService<ModelClass, FieldType, RepositoryType> {

    public static final int DEFAULT_PAGE_SIZE = 50;
    public static final int MAX_PAGE_SIZE = 200;

    private final VortexCrudContext<ModelClass, FieldType, RepositoryType> context;
    private final VortexCrudTransactions transactions;
    private final ApiValueConverter<ModelClass, FieldType, RepositoryType> converter;
    private final Map<String, ApiResourceDefinition<ModelClass, FieldType, RepositoryType>> definitions = new LinkedHashMap<>();
    private final Map<String, ApiVersion> versions = new LinkedHashMap<>();

    public ApiResourceService(VortexCrudContext<ModelClass, FieldType, RepositoryType> context, VortexCrudTransactions transactions) {
        this.context = context;
        this.transactions = transactions;
        this.converter = new ApiValueConverter<>(context);
        var configuration = context.configService().configuration();
        if (!configuration.apiResources().isEmpty()
                && (context.rbacPermissionChecker() == null || configuration.identityAndAccessManagement() == null)) {
            throw new IllegalStateException("API resources need user management and role checks. Add a user store such as "
                    + "security:userstore-local and set Application.identityAndAccessManagement()");
        }
        if (!configuration.apiResources().isEmpty() && configuration.identityAndAccessManagement().apiKeys() == null) {
            throw new IllegalStateException("API resources need API keys, because clients can't sign in with a password. "
                    + "Set apiKeys() in the identityAndAccessManagement()");
        }
        configuration.apiResources()
                .forEach((name, resource) -> definitions.put(name, ApiResourceDefinition.of(name, resource, context)));
        var declared = configuration.apiVersions().versions();
        for (int i = 0; i < declared.size(); i++) {
            var newerChanges = declared.subList(i + 1, declared.size()).stream().flatMap(version -> version.changes().stream()).toList();
            versions.put(declared.get(i).name(), new ApiVersion(declared.get(i).name(), this, newerChanges));
        }
    }

    public Collection<ApiResourceDefinition<ModelClass, FieldType, RepositoryType>> definitions() {
        return Collections.unmodifiableCollection(definitions.values());
    }

    /** From the oldest to the newest. */
    public Collection<ApiVersion> versions() {
        return Collections.unmodifiableCollection(versions.values());
    }

    /** Clients that don't name a version get the oldest one, so that a new version never breaks them. */
    public ApiVersion version(String name) {
        ApiVersion version = name == null ? versions.values().iterator().next() : versions.get(name);
        if (version == null) {
            throw new ApiResourceException(Code.INVALID, "There is no API version '" + name + "'. Available: " + String.join(", ", versions.keySet()));
        }
        return version;
    }

    /** @param filters expected values by public field name */
    public ApiPage list(String name, Map<String, ?> filters, int page, int size) {
        var definition = readable(name);
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE || (long) page * size > Integer.MAX_VALUE) {
            throw new ApiResourceException(Code.INVALID, "The page must not be negative and the size must be between 1 and " + MAX_PAGE_SIZE);
        }
        var access = access(definition);
        List<RouteFilter<FieldType>> allFilters = new ArrayList<>(definition.resource().filters());
        allFilters.addAll(requestedFilters(definition, access, filters));
        if (hasFilterWithoutValue(allFilters)) {
            return new ApiPage(List.of(), page, size, 0);
        }
        var items = definition.dataStore().getRecordsFromTableWhereFiltersEqual(allFilters, page * size, size).stream()
                .map(entity -> toPlain(definition, access, entity))
                .toList();
        return new ApiPage(items, page, size, definition.dataStore().countWhereFiltersEqual(allFilters));
    }

    public Map<String, Object> get(String name, String id) {
        var definition = readable(name);
        return toPlain(definition, access(definition), require(definition, id));
    }

    public Map<String, Object> create(String name, Map<String, ?> values) {
        var definition = changeable(name, ApiOperation.CREATE);
        if (!context.canWrite(definition.resource())) {
            throw forbidden();
        }
        var access = access(definition);
        return write(definition, () -> {
            Object entity = definition.dataStore().newInstance();
            Map<String, Object> allValues = new LinkedHashMap<>(values);
            definition.attributes().stream()
                    .filter(attribute -> attribute.required() && !attribute.readOnly())
                    .forEach(attribute -> allValues.putIfAbsent(attribute.name(), null));
            apply(definition, access, entity, allValues);
            Object id = definition.dataStore().insertRecord(entity);
            return reload(definition, access, String.valueOf(id));
        });
    }

    /** Changes the given fields and keeps all others. */
    public Map<String, Object> update(String name, String id, Map<String, ?> values) {
        var definition = changeable(name, ApiOperation.UPDATE);
        var access = access(definition);
        return write(definition, () -> {
            Object entity = definition.dataStore().copyForUpdate(requireWritable(definition, id));
            apply(definition, access, entity, values);
            definition.dataStore().updateRecordById(entity);
            return reload(definition, access, id);
        });
    }

    public void delete(String name, String id) {
        var definition = changeable(name, ApiOperation.DELETE);
        write(definition, () -> {
            requireWritable(definition, id);
            definition.dataStore().deleteRecordById(definition.dataStore().parseId(id));
            return null;
        });
    }

    private ApiResourceDefinition<ModelClass, FieldType, RepositoryType> readable(String name) {
        var definition = definitions.get(name);
        if (definition == null) {
            throw new ApiResourceException(Code.NOT_FOUND, "There is no resource '" + name + "'");
        }
        if (!context.rbacPermissionChecker().hasUserReadAccessToRoute(definition.resource())) {
            throw forbidden();
        }
        return definition;
    }

    private ApiResourceDefinition<ModelClass, FieldType, RepositoryType> changeable(String name, ApiOperation operation) {
        var definition = readable(name);
        if (!definition.operations().contains(operation)) {
            throw new ApiResourceException(Code.UNSUPPORTED, "'" + name + "' does not support " + operation.name().toLowerCase());
        }
        return definition;
    }

    /** Access of the current user by public field name. Fields without access are missing. */
    private Map<String, FieldAccessLevel> access(ApiResourceDefinition<ModelClass, FieldType, RepositoryType> definition) {
        Map<String, FieldAccessLevel> access = new LinkedHashMap<>();
        definition.attributes().forEach(attribute -> {
            var level = context.rbacPermissionChecker().getUserFieldAccess(definition.resource(), attribute.field());
            if (level != FieldAccessLevel.NONE) {
                access.put(attribute.name(), attribute.readOnly() ? FieldAccessLevel.READ_ONLY : level);
            }
        });
        return access;
    }

    private Optional<Object> find(ApiResourceDefinition<ModelClass, FieldType, RepositoryType> definition, String id) {
        List<RouteFilter<FieldType>> filters = new ArrayList<>(definition.resource().filters());
        try {
            filters.add(new StaticRouteFilter<>(definition.idField(), definition.dataStore().parseId(id)));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
        return hasFilterWithoutValue(filters) ? Optional.empty()
                : definition.dataStore().getRecordsFromTableWhereFiltersEqual(filters, 0, 1).stream().findFirst();
    }

    private Object require(ApiResourceDefinition<ModelClass, FieldType, RepositoryType> definition, String id) {
        return find(definition, id).orElseThrow(() ->
                new ApiResourceException(Code.NOT_FOUND, "There is no record '" + id + "' in '" + definition.name() + "'"));
    }

    private Object requireWritable(ApiResourceDefinition<ModelClass, FieldType, RepositoryType> definition, String id) {
        Object entity = require(definition, id);
        if (!context.canWrite(definition.resource(), entity)) {
            throw forbidden();
        }
        return entity;
    }

    /** Fails and thereby rolls back if the written record is outside the record filters. */
    private Map<String, Object> reload(ApiResourceDefinition<ModelClass, FieldType, RepositoryType> definition,
                                       Map<String, FieldAccessLevel> access, String id) {
        return toPlain(definition, access, find(definition, id).orElseThrow(this::forbidden));
    }

    private boolean hasFilterWithoutValue(List<RouteFilter<FieldType>> filters) {
        return filters.stream().anyMatch(filter -> filter.value() == null);
    }

    private List<RouteFilter<FieldType>> requestedFilters(ApiResourceDefinition<ModelClass, FieldType, RepositoryType> definition,
                                                          Map<String, FieldAccessLevel> access, Map<String, ?> requested) {
        List<RouteFilter<FieldType>> filters = new ArrayList<>();
        Map<String, String> errors = new LinkedHashMap<>();
        requested.forEach((name, input) -> {
            var attribute = attribute(definition, name);
            if (attribute == null || !access.containsKey(name)) {
                errors.put(name, "is unknown");
            } else if (input == null || attribute.type() == ApiFieldType.SELECT_LIST || attribute.type() == ApiFieldType.FILE) {
                errors.put(name, "cannot be filtered by this value");
            } else {
                try {
                    filters.add(new StaticRouteFilter<>(attribute.key(), converter.toFilterValue(attribute, input)));
                } catch (IllegalArgumentException e) {
                    errors.put(name, e.getMessage());
                }
            }
        });
        rejectIfInvalid(errors);
        return filters;
    }

    private void apply(ApiResourceDefinition<ModelClass, FieldType, RepositoryType> definition,
                       Map<String, FieldAccessLevel> access, Object entity, Map<String, ?> values) {
        Map<String, String> errors = new LinkedHashMap<>();
        Map<FieldType, Object> accepted = new LinkedHashMap<>();
        values.forEach((name, input) -> {
            var attribute = attribute(definition, name);
            if (attribute == null || !access.containsKey(name)) {
                errors.put(name, ApiResourceDefinition.ID.equals(name) ? "is read-only" : "is unknown");
            } else if (access.get(name) != FieldAccessLevel.WRITE) {
                errors.put(name, "is read-only");
            } else {
                try {
                    Object formValue = converter.toFormValue(attribute, input);
                    converter.validate(attribute, formValue, definition.dataStore().getModelClass())
                            .ifPresent(message -> errors.put(name, message));
                    accepted.put(attribute.key(), converter.toModel(attribute, formValue));
                } catch (IllegalArgumentException e) {
                    errors.put(name, e.getMessage());
                }
            }
        });
        rejectIfInvalid(errors);
        accepted.forEach((key, value) -> context.reflectionService().setValue(entity, key, value));
    }

    private void rejectIfInvalid(Map<String, String> errors) {
        if (!errors.isEmpty()) {
            throw new ApiResourceException(Code.INVALID, "Some fields are invalid", errors);
        }
    }

    private <T> T write(ApiResourceDefinition<ModelClass, FieldType, RepositoryType> definition, Supplier<T> operation) {
        try {
            return transactions.execute(operation);
        } catch (HookValidationException e) {
            throw rejectedByHook(definition, e);
        } catch (DataIntegrityViolationException e) {
            throw new ApiResourceException(Code.CONFLICT, "The change conflicts with other records or a database rule");
        }
    }

    private ApiResourceException rejectedByHook(ApiResourceDefinition<ModelClass, FieldType, RepositoryType> definition, HookValidationException e) {
        HookValidationException translated = e.translated((key, parameters) ->
                context.translationService().getTranslation(key, LocaleContextHolder.getLocale(), parameters));
        Map<String, String> errors = new LinkedHashMap<>();
        definition.attributes().stream()
                .filter(attribute -> translated.getFieldErrors().containsKey(attribute.key()))
                .forEach(attribute -> errors.put(attribute.name(), translated.getFieldErrors().get(attribute.key())));
        return new ApiResourceException(Code.INVALID, translated.getMessage(), errors);
    }

    private Map<String, Object> toPlain(ApiResourceDefinition<ModelClass, FieldType, RepositoryType> definition,
                                        Map<String, FieldAccessLevel> access, Object entity) {
        Map<String, Object> values = new LinkedHashMap<>();
        Object id = context.reflectionService().getValue(entity, definition.idField());
        values.put(ApiResourceDefinition.ID, id instanceof Number ? id : String.valueOf(id));
        definition.attributes().stream()
                .filter(attribute -> access.containsKey(attribute.name()))
                .forEach(attribute -> values.put(attribute.name(),
                        converter.toPlain(attribute, context.reflectionService().getValue(entity, attribute.key()))));
        return values;
    }

    private ApiAttribute<ModelClass, FieldType, RepositoryType> attribute(
            ApiResourceDefinition<ModelClass, FieldType, RepositoryType> definition, String name) {
        return definition.attributes().stream().filter(attribute -> attribute.name().equals(name)).findFirst().orElse(null);
    }

    private ApiResourceException forbidden() {
        return new ApiResourceException(Code.FORBIDDEN, "You don't have access to this");
    }
}
