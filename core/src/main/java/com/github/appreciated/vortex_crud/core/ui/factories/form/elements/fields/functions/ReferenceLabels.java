package com.github.appreciated.vortex_crud.core.ui.factories.form.elements.fields.functions;

import com.github.appreciated.vortex_crud.core.config.model.Field;
import com.github.appreciated.vortex_crud.core.config.model.fields.ReferenceField;
import com.github.appreciated.vortex_crud.core.entity.VortexCrudDataStoreUtilStrategy;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Shows references by the configured fields of the record they refer to instead of its ID. Use one instance for each
 * list, because it reads every referenced record only once.
 */
public class ReferenceLabels<FieldType> {
    private final ReflectionService<FieldType> reflectionService;
    private final ReferenceFieldValueStrategy references;
    private final VortexCrudDataStoreUtilStrategy dataStoreUtil;
    private final Map<Object, String> labels = new HashMap<>();

    public ReferenceLabels(ReflectionService<FieldType> reflectionService, ReferenceFieldValueStrategy references,
                           VortexCrudDataStoreUtilStrategy dataStoreUtil) {
        this.reflectionService = reflectionService;
        this.references = references;
        this.dataStoreUtil = dataStoreUtil;
    }

    /** The label of a reference, or the value itself for all other fields. */
    public Object of(Object record, FieldType field, Field<?, FieldType, ?> config) {
        Object value = reflectionService.getValue(record, field);
        if (value == null || !(config instanceof ReferenceField<?, FieldType, ?> reference) || reference.children() == null) {
            return value;
        }
        return labels.computeIfAbsent(List.of(field, value), key -> {
            Object referenced = references.processIncomingValue(value, reference.dataStore(), dataStoreUtil).getEntityValue();
            return referenced == null ? "" : reference.children().stream()
                    .map(child -> reflectionService.getString(referenced, child)).collect(Collectors.joining(", "));
        });
    }
}
