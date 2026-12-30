package com.github.appreciated.vortex_crud.core.ui.factories.route.list;

import com.github.appreciated.vortex_crud.core.config.model.DataStoreConfig;
import com.github.appreciated.vortex_crud.core.config.model.Field;
import com.github.appreciated.vortex_crud.core.config.model.InternalFormElement;
import com.github.appreciated.vortex_crud.core.config.model.ListRoute;
import com.github.appreciated.vortex_crud.core.config.model.RouteFilter;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.core.ui.factories.form.elements.fields.functions.ReferenceLabels;
import com.vaadin.flow.component.Component;
import tools.jackson.databind.ObjectMapper;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Streams records page-by-page from a {@link VortexCrudDataStore} respecting active filters
 * into RFC 4180 CSV (with UTF-8 BOM for Excel) or formatted JSON.
 */
public final class DataExportSupport {

    private static final int PAGE_SIZE = 500;
    private static final int MAX_EXPORT_ROWS = 50_000;
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private DataExportSupport() {
    }

    public static <ModelClass, FieldType, RepositoryType> byte[] exportCsv(
            ListRoute<ModelClass, FieldType, RepositoryType> route,
            List<RouteFilter<FieldType>> activeFilters,
            String searchText,
            VortexCrudContext<ModelClass, FieldType, RepositoryType> context,
            Component i18nHost) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        // UTF-8 BOM so Excel opens non-ASCII characters cleanly
        out.write(0xEF);
        out.write(0xBB);
        out.write(0xBF);
        try (PrintWriter writer = new PrintWriter(new OutputStreamWriter(out, StandardCharsets.UTF_8))) {
            List<InternalFormElement<FieldType>> columns = route.columns();
            List<String> headers = columns.stream()
                    .map(c -> csvEscape(i18nHost.getTranslation(c.label())))
                    .toList();
            writer.println(String.join(",", headers));

            forEachPage(route, activeFilters, searchText, context, (page, labels) -> {
                Map<FieldType, Field<ModelClass, FieldType, RepositoryType>> fields = route.dataStoreConfig().fields();
                for (Object row : page) {
                    List<String> cells = new ArrayList<>(columns.size());
                    for (InternalFormElement<FieldType> col : columns) {
                        Object resolved = labels.of(row, col.field(), fields.get(col.field()));
                        cells.add(csvEscape(Objects.toString(resolved, "")));
                    }
                    writer.println(String.join(",", cells));
                }
            });
        }
        return out.toByteArray();
    }

    public static <ModelClass, FieldType, RepositoryType> byte[] exportJson(
            ListRoute<ModelClass, FieldType, RepositoryType> route,
            List<RouteFilter<FieldType>> activeFilters,
            String searchText,
            VortexCrudContext<ModelClass, FieldType, RepositoryType> context) {
        List<Map<String, Object>> rows = new ArrayList<>();
        List<InternalFormElement<FieldType>> columns = route.columns();
        Map<FieldType, Field<ModelClass, FieldType, RepositoryType>> fields = route.dataStoreConfig().fields();
        forEachPage(route, activeFilters, searchText, context, (page, labels) -> {
            for (Object row : page) {
                Map<String, Object> obj = new LinkedHashMap<>();
                for (InternalFormElement<FieldType> col : columns) {
                    String name = context.fieldNameResolver().getKeyForFieldType(col.field());
                    Object resolved = labels.of(row, col.field(), fields.get(col.field()));
                    obj.put(name, resolved != null ? resolved.toString() : null);
                }
                rows.add(obj);
            }
        });
        try {
            return MAPPER.writerWithDefaultPrettyPrinter().writeValueAsBytes(rows);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to serialize JSON export", e);
        }
    }

    @FunctionalInterface
    private interface PageConsumer<FieldType> {
        void accept(List<Object> page, ReferenceLabels<FieldType> labels);
    }

    private static <ModelClass, FieldType, RepositoryType> void forEachPage(
            ListRoute<ModelClass, FieldType, RepositoryType> route,
            List<RouteFilter<FieldType>> activeFilters,
            String searchText,
            VortexCrudContext<ModelClass, FieldType, RepositoryType> context,
            PageConsumer<FieldType> consumer) {
        VortexCrudDataStore<FieldType, ModelClass> store = route.dataStoreInstance();
        DataStoreConfig<ModelClass, FieldType, RepositoryType> config = route.dataStoreConfig();
        Map<FieldType, Field<ModelClass, FieldType, RepositoryType>> fields = config.fields();
        var labels = new ReferenceLabels<>(context.reflectionService(), context.referenceFieldValueStrategy(), context.dataStoreUtil());

        int offset = 0;
        while (offset < MAX_EXPORT_ROWS) {
            List<ModelClass> batch;
            if (searchText != null && !searchText.isBlank() && route.searchField() != null) {
                batch = store.getRecordsFromTableWhereColumnLikeAndFiltersEqual(route.searchField(), searchText, activeFilters, offset, PAGE_SIZE);
            } else {
                batch = store.getRecordsFromTableWhereFiltersEqual(activeFilters, offset, PAGE_SIZE);
            }
            if (batch.isEmpty()) {
                break;
            }
            List<Object> page = new ArrayList<>(batch);
            for (InternalFormElement<FieldType> col : route.columns()) {
                labels.load(page, col.field(), fields.get(col.field()));
            }
            consumer.accept(page, labels);
            if (batch.size() < PAGE_SIZE) {
                break;
            }
            offset += batch.size();
        }
    }

    static String csvEscape(String value) {
        if (value == null) {
            return "";
        }
        if (value.contains(",") || value.contains("\"") || value.contains("\n") || value.contains("\r")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }

    public static ByteArrayInputStream streamOf(byte[] bytes) {
        return new ByteArrayInputStream(bytes);
    }
}
