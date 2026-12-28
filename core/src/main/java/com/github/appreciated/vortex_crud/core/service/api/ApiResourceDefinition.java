package com.github.appreciated.vortex_crud.core.service.api;

import com.github.appreciated.vortex_crud.core.config.model.fields.SelectField;
import com.github.appreciated.vortex_crud.core.config.model.fields.MultiSelectValueField;
import com.github.appreciated.vortex_crud.core.config.model.ApiOperation;
import com.github.appreciated.vortex_crud.core.config.model.ApiResource;
import com.github.appreciated.vortex_crud.core.config.model.ApiResourceField;
import com.github.appreciated.vortex_crud.core.config.model.Field;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.springframework.util.ReflectionUtils;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/** A checked {@link ApiResource} with resolved names and types. */
public record ApiResourceDefinition<ModelClass, FieldType, RepositoryType>(
        String name,
        ApiResource<ModelClass, FieldType, RepositoryType> resource,
        VortexCrudDataStore<FieldType, Object> dataStore,
        FieldType idField,
        List<ApiAttribute<ModelClass, FieldType, RepositoryType>> attributes
) {

    public static final String ID = "id";

    public Set<ApiOperation> operations() {
        return resource.operations();
    }

    @SuppressWarnings("unchecked")
    static <M, F, R> ApiResourceDefinition<M, F, R> of(String name, ApiResource<M, F, R> resource, VortexCrudContext<M, F, R> context) {
        if (!name.matches("[a-z][A-Za-z0-9]*(-[A-Za-z0-9]+)*")) {
            throw invalid(name, "the name must consist of letters, digits and single hyphens");
        }
        var dataStore = (VortexCrudDataStore<F, Object>) resource.dataStoreConfig().dataStoreInstance();
        F idField = dataStore.getIdField();
        Set<String> names = new HashSet<>(Set.of(ID));
        List<ApiAttribute<M, F, R>> attributes = new ArrayList<>();
        for (ApiResourceField<F> published : resource.fields()) {
            F key = published.field();
            if (key.equals(idField)) {
                continue;
            }
            String attributeName = published.name() != null ? published.name() : context.fieldNameResolver().getKeyForFieldType(key);
            if (!attributeName.matches("[A-Za-z][A-Za-z0-9_]*") || !names.add(attributeName)) {
                throw invalid(name, "'" + attributeName + "' is not a valid field name or used twice");
            }
            Field<M, F, R> field = resource.dataStoreConfig().fields().get(key);
            if (field == null) {
                throw invalid(name, "field '" + attributeName + "' is not configured in its datastore");
            }
            Class<?> modelType = context.fieldTypeValidator() == null ? null
                    : context.fieldTypeValidator().getFieldType(dataStore.getModelClass(), key);
            ApiFieldType type = ApiFieldType.of(field);
            boolean collectionOfRecords = type == ApiFieldType.REFERENCE && modelType != null && Iterable.class.isAssignableFrom(modelType);
            if (type == null || collectionOfRecords) {
                throw invalid(name, "field '" + attributeName + "' of type " + field.getClass().getSimpleName() + " cannot be published");
            }
            boolean readOnly = published.readOnly() || type == ApiFieldType.ID || type == ApiFieldType.FILE;
            attributes.add(new ApiAttribute<>(attributeName, type, readOnly, isRequired(field, dataStore.getModelClass(), key), key, field, modelType, options(field, context)));
        }
        return new ApiResourceDefinition<>(name, resource, dataStore, idField, List.copyOf(attributes));
    }

    /** Entities can also declare required properties with bean validation annotations. */
    private static boolean isRequired(Field<?, ?, ?> field, Class<?> modelClass, Object key) {
        if (field.required()) {
            return true;
        }
        java.lang.reflect.Field property = key instanceof String name ? ReflectionUtils.findField(modelClass, name) : null;
        return property != null && Stream.of(NotNull.class, NotBlank.class, NotEmpty.class).anyMatch(property::isAnnotationPresent);
    }

    private static List<String> options(Field<?, ?, ?> field, VortexCrudContext<?, ?, ?> context) {
        String select = switch (field) {
            case SelectField<?, ?, ?> f -> f.values();
            case MultiSelectValueField<?, ?, ?> f -> f.values();
            default -> null;
        };
        return select == null ? List.of() : context.configService().configuration().selects().configs().get(select).keySet().stream()
                .map(ApiValueConverter::optionName)
                .toList();
    }

    private static IllegalStateException invalid(String name, String reason) {
        return new IllegalStateException("Invalid API resource '" + name + "': " + reason);
    }
}
