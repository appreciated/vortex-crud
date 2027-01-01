package com.github.appreciated.vortex_forge.core.ui.factories.form.elements.fields.functions;

import com.github.appreciated.vortex_forge.core.config.model.Field;
import com.github.appreciated.vortex_forge.core.config.model.fields.ReferenceField;
import com.github.appreciated.vortex_forge.core.entity.VortexDataStoreUtilStrategy;
import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Shows references by the configured fields of the record they refer to instead of its ID. Use one instance for each
 * list, because it reads every referenced record only once. Call {@link #load} with the records of a page before
 * showing them, so that their references are read with a single query.
 */
public class ReferenceLabels<FieldType> {
    private final ReflectionService<FieldType> reflectionService;
    private final ReferenceFieldValueStrategy references;
    private final VortexDataStoreUtilStrategy dataStoreUtil;
    private final Map<Object, String> labels = new HashMap<>();

    public ReferenceLabels(ReflectionService<FieldType> reflectionService, ReferenceFieldValueStrategy references,
                           VortexDataStoreUtilStrategy dataStoreUtil) {
        this.reflectionService = reflectionService;
        this.references = references;
        this.dataStoreUtil = dataStoreUtil;
    }

    /** Reads the records that a field of the given records refers to. Does nothing for other fields. */
    public void load(Collection<?> records, FieldType field, Field<?, FieldType, ?> config) {
        if (config instanceof ReferenceField<?, FieldType, ?>) {
            loadIds(records.stream()
                    .map(record -> reflectionService.getValue(record, field))
                    .filter(Objects::nonNull)
                    .map(value -> references.getReferencedId(value, dataStoreUtil))
                    .toList(), field, config);
        }
    }

    /** Reads the records with the given IDs for {@link #ofId}. Does nothing if the field is not a reference. */
    public void loadIds(Collection<?> ids, FieldType field, Field<?, FieldType, ?> config) {
        if (!(config instanceof ReferenceField<?, FieldType, ?> reference) || reference.children() == null) {
            return;
        }
        Set<Object> missing = ids.stream()
                .filter(id -> id != null && !labels.containsKey(key(field, id)))
                .collect(Collectors.toSet());
        if (missing.isEmpty()) {
            return;
        }
        reference.dataStore().getRecordsByIds(missing).forEach((id, referenced) -> labels.put(key(field, id), label(referenced, reference, reflectionService)));
        missing.forEach(id -> labels.putIfAbsent(key(field, id), ""));
    }

    /** The label of a record that {@link #loadIds} has read, or nothing if it doesn't exist or can't be shown. */
    public Optional<String> ofId(Object id, FieldType field) {
        return Optional.ofNullable(labels.get(key(field, id))).filter(label -> !label.isEmpty());
    }

    /** The label of a reference, or the value itself for all other fields. */
    public Object of(Object record, FieldType field, Field<?, FieldType, ?> config) {
        Object value = reflectionService.getValue(record, field);
        if (value == null || !(config instanceof ReferenceField<?, FieldType, ?> reference) || reference.children() == null) {
            return value;
        }
        load(List.of(record), field, config);
        return labels.getOrDefault(key(field, references.getReferencedId(value, dataStoreUtil)), "");
    }

    /** The configured fields of a referenced record, without those that are empty. */
    public static <FieldType> String label(Object referenced, ReferenceField<?, FieldType, ?> reference, ReflectionService<FieldType> reflectionService) {
        return reference.children().stream().map(child -> reflectionService.getString(referenced, child))
                .filter(text -> text != null && !text.isBlank())
                .collect(Collectors.joining(", "));
    }

    /** The same ID can have different number types in both tables. */
    private static Object key(Object field, Object id) {
        return List.of(field, String.valueOf(id));
    }
}
