package com.github.appreciated.vortex_forge.core.service.api;

import com.github.appreciated.vortex_forge.core.config.model.ApiVersions.Change;
import com.github.appreciated.vortex_forge.core.config.model.ApiVersions.RemovedField;
import com.github.appreciated.vortex_forge.core.config.model.ApiVersions.RenamedField;
import com.github.appreciated.vortex_forge.core.config.model.ApiVersions.RequiredField;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** Access to the published resources for clients of one version. Newer changes are converted in both directions. */
public final class ApiVersion {

    private final String name;
    private final ApiResourceService<?, ?, ?> service;
    private final List<Change> newerChanges;
    private final Map<String, ApiResourceDescription> resources = new LinkedHashMap<>();

    /** @param newerChanges from the oldest to the newest */
    ApiVersion(String name, ApiResourceService<?, ?, ?> service, List<Change> newerChanges) {
        this.name = name;
        this.service = service;
        this.newerChanges = List.copyOf(newerChanges);
        service.definitions().forEach(definition -> resources.put(definition.name(), describe(definition)));
        newerChanges.forEach(change -> {
            if (!resources.containsKey(change.resource())) {
                throw invalid(change);
            }
        });
    }

    public String name() {
        return name;
    }

    public List<ApiResourceDescription> resources() {
        return List.copyOf(resources.values());
    }

    /** @see ApiResourceService#list */
    public ApiPage list(String resource, Map<String, ?> filters, int page, int size) {
        rejectUnknown(resource, filters, true);
        Map<String, Object> converted = new LinkedHashMap<>(filters);
        for (Change change : changes(resource)) {
            if (change instanceof RenamedField renamed) {
                converted = rename(converted, renamed.from(), renamed.to());
            }
        }
        Map<String, Object> newFilters = converted;
        ApiPage result = convertErrors(resource, () -> service.list(resource, newFilters, page, size));
        return new ApiPage(result.items().stream().map(item -> toOld(resource, item)).toList(), result.page(), result.size(), result.total());
    }

    public Map<String, Object> get(String resource, String id) {
        return toOld(resource, service.get(resource, id));
    }

    public Map<String, Object> create(String resource, Map<String, ?> values) {
        Map<String, Object> converted = toNew(resource, values, true);
        return toOld(resource, convertErrors(resource, () -> service.create(resource, converted)));
    }

    /** @see ApiResourceService#update */
    public Map<String, Object> update(String resource, String id, Map<String, ?> values) {
        Map<String, Object> converted = toNew(resource, values, false);
        return toOld(resource, convertErrors(resource, () -> service.update(resource, id, converted)));
    }

    public void delete(String resource, String id) {
        service.delete(resource, id);
    }

    private ApiResourceDescription describe(ApiResourceDefinition<?, ?, ?> definition) {
        List<ApiProperty> properties = new ArrayList<>();
        definition.attributes().forEach(attribute -> properties.add(new ApiProperty(attribute.name(), attribute.type(), attribute.readOnly(),
                attribute.required() && !attribute.readOnly(),
                attribute.type() != ApiFieldType.SELECT_LIST && attribute.type() != ApiFieldType.FILE, attribute.options())));
        for (Change change : changes(definition.name()).reversed()) {
            int index = indexOf(properties, change instanceof RenamedField renamed ? renamed.to() : fieldName(change));
            if ((index < 0) != (change instanceof RemovedField)
                    || change instanceof RenamedField renamed && indexOf(properties, renamed.from()) >= 0) {
                throw invalid(change);
            }
            switch (change) {
                case RenamedField renamed -> properties.set(index, withName(properties.get(index), renamed.from()));
                case RemovedField removed -> properties.add(new ApiProperty(removed.name(), removed.type(), false, false, false, List.of()));
                case RequiredField required -> properties.set(index, optional(properties.get(index)));
            }
        }
        return new ApiResourceDescription(definition.name(), definition.operations(), List.copyOf(properties));
    }

    private String fieldName(Change change) {
        return switch (change) {
            case RenamedField renamed -> renamed.from();
            case RemovedField removed -> removed.name();
            case RequiredField required -> required.name();
        };
    }

    private int indexOf(List<ApiProperty> properties, String property) {
        return properties.stream().map(ApiProperty::name).toList().indexOf(property);
    }

    private ApiProperty withName(ApiProperty property, String newName) {
        return new ApiProperty(newName, property.type(), property.readOnly(), property.required(), property.filterable(), property.options());
    }

    private ApiProperty optional(ApiProperty property) {
        return new ApiProperty(property.name(), property.type(), property.readOnly(), false, property.filterable(), property.options());
    }

    private Map<String, Object> toNew(String resource, Map<String, ?> values, boolean create) {
        rejectUnknown(resource, values, false);
        Map<String, Object> converted = new LinkedHashMap<>(values);
        for (Change change : changes(resource)) {
            switch (change) {
                case RenamedField renamed -> converted = rename(converted, renamed.from(), renamed.to());
                case RemovedField removed -> converted.remove(removed.name());
                case RequiredField required -> {
                    if (create ? converted.get(required.name()) == null
                            : converted.containsKey(required.name()) && converted.get(required.name()) == null) {
                        converted.put(required.name(), required.valueForOldClients());
                    }
                }
            }
        }
        return converted;
    }

    private Map<String, Object> toOld(String resource, Map<String, Object> values) {
        Map<String, Object> converted = values;
        for (Change change : changes(resource).reversed()) {
            switch (change) {
                case RenamedField renamed -> converted = rename(converted, renamed.to(), renamed.from());
                case RemovedField removed -> {
                    converted = new LinkedHashMap<>(converted);
                    converted.put(removed.name(), removed.valueForOldClients().apply(Collections.unmodifiableMap(converted)));
                }
                case RequiredField required -> {
                }
            }
        }
        return converted;
    }

    /** Names that only newer versions know must not be accepted, or a client could depend on both. */
    private void rejectUnknown(String resource, Map<String, ?> values, boolean asFilters) {
        if (changes(resource).isEmpty()) {
            return;
        }
        List<String> known = resources.get(resource).properties().stream()
                .filter(property -> !asFilters || property.filterable())
                .map(ApiProperty::name)
                .toList();
        Map<String, String> unknown = new LinkedHashMap<>();
        values.keySet().stream()
                .filter(field -> !field.equals(ApiResourceDefinition.ID) && !known.contains(field))
                .forEach(field -> unknown.put(field, asFilters ? "cannot be filtered" : "is unknown"));
        if (!unknown.isEmpty()) {
            throw new ApiResourceException(ApiResourceException.Code.INVALID, "Some fields are invalid", unknown);
        }
    }

    private <T> T convertErrors(String resource, Supplier<T> request) {
        try {
            return request.get();
        } catch (ApiResourceException e) {
            Map<String, String> errors = e.fieldErrors();
            for (Change change : changes(resource).reversed()) {
                if (change instanceof RenamedField renamed) {
                    errors = rename(errors, renamed.to(), renamed.from());
                }
            }
            throw new ApiResourceException(e.code(), e.getMessage(), errors);
        }
    }

    private <T> Map<String, T> rename(Map<String, T> values, String from, String to) {
        Map<String, T> renamed = new LinkedHashMap<>();
        values.forEach((field, value) -> renamed.put(field.equals(from) ? to : field, value));
        return renamed;
    }

    private List<Change> changes(String resource) {
        return newerChanges.stream().filter(change -> change.resource().equals(resource)).toList();
    }

    private IllegalStateException invalid(Change change) {
        return new IllegalStateException("The API change " + change + " doesn't match the published resources and later changes");
    }
}
