package com.github.appreciated.vortex_forge.core.data_provider;

import com.github.appreciated.vortex_forge.core.config.model.ContainsRouteFilter;
import com.github.appreciated.vortex_forge.core.config.model.OrRouteFilter;
import com.github.appreciated.vortex_forge.core.config.model.RouteFilter;
import com.github.appreciated.vortex_forge.core.config.model.fields.ReferenceField;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStore;
import com.vaadin.flow.data.provider.CallbackDataProvider;
import com.vaadin.flow.data.provider.Query;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

/** Reads the records that the input of a reference offers page by page, the way its {@link ReferenceField} is configured. */
public class ReferenceDataProvider<FieldType> extends CallbackDataProvider<Object, String> {

    public ReferenceDataProvider(ReferenceField<?, FieldType, ?> reference, List<RouteFilter<FieldType>> filters) {
        super(query -> fetch(reference, filters, query), query -> isTooShort(reference, text(query)) ? 0 : provider(reference, filters, text(query)).size(withoutUnusedText(reference, query)));
    }

    private static <FieldType> Stream<Object> fetch(ReferenceField<?, FieldType, ?> reference, List<RouteFilter<FieldType>> filters, Query<Object, String> query) {
        String text = text(query);
        if (isTooShort(reference, text)) {
            return Stream.of();
        }
        if (reference.search() != null && !text.isBlank()) {
            List<?> ids = reference.search().findIds(text, query.getOffset(), query.getLimit());
            // The same ID can have different number types
            Map<String, Object> records = new HashMap<>();
            reference.dataStore().getRecordsByIds(new LinkedHashSet<>(ids)).forEach((id, record) -> records.put(String.valueOf(id), record));
            return ids.stream().map(id -> records.get(String.valueOf(id))).filter(Objects::nonNull);
        }
        return provider(reference, filters, text).fetch(withoutUnusedText(reference, query));
    }

    private static <FieldType> GenericFilterableDataProvider<FieldType> provider(ReferenceField<?, FieldType, ?> reference, List<RouteFilter<FieldType>> filters, String text) {
        VortexDataStore<FieldType, ?> dataStore = reference.dataStore();
        if (!searchesSeveralFields(reference)) {
            return new GenericFilterableDataProvider<>(dataStore, reference.searchField(), filters, reference.orderField());
        }
        List<RouteFilter<FieldType>> all = new ArrayList<>(filters);
        if (!text.isEmpty()) {
            all.add(new OrRouteFilter<>(Stream.concat(Stream.of(reference.searchField()), reference.searchFields().stream())
                    .<RouteFilter<FieldType>>map(field -> new ContainsRouteFilter<>(field, text)).toList()));
        }
        return new GenericFilterableDataProvider<>(dataStore, null, all, reference.orderField());
    }

    /** With several fields, the text is already one of the filters. */
    private static Query<Object, String> withoutUnusedText(ReferenceField<?, ?, ?> reference, Query<Object, String> query) {
        return searchesSeveralFields(reference) ? new Query<>(query.getOffset(), query.getLimit(), List.of(), null, "") : query;
    }

    private static boolean searchesSeveralFields(ReferenceField<?, ?, ?> reference) {
        return reference.searchFields() != null && !reference.searchFields().isEmpty();
    }

    private static boolean isTooShort(ReferenceField<?, ?, ?> reference, String text) {
        return !text.isEmpty() && text.length() < reference.minSearchLength();
    }

    private static String text(Query<Object, String> query) {
        return query.getFilter().orElse("").strip();
    }
}
