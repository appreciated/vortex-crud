package com.github.appreciated.vortex_crud.core.ui.factories.route.list;

import com.github.appreciated.vortex_crud.core.config.model.DataStoreConfig;
import com.github.appreciated.vortex_crud.core.config.model.Field;
import com.github.appreciated.vortex_crud.core.config.model.FormElement;
import com.github.appreciated.vortex_crud.core.config.model.ListRoute;
import com.github.appreciated.vortex_crud.core.config.model.fields.CheckboxField;
import com.github.appreciated.vortex_crud.core.config.model.fields.DateField;
import com.github.appreciated.vortex_crud.core.config.model.fields.IntegerField;
import com.github.appreciated.vortex_crud.core.config.model.fields.NumericIdField;
import com.github.appreciated.vortex_crud.core.config.model.fields.TextField;
import com.github.appreciated.vortex_crud.core.entity.VortexCrudDataStoreUtilStrategy;
import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStoreFieldNameResolver;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.github.appreciated.vortex_crud.core.testsupport.MapReflectionService;
import com.github.appreciated.vortex_crud.core.testsupport.VaadinTestEnv;
import com.github.appreciated.vortex_crud.core.ui.factories.form.elements.fields.functions.ReferenceFieldValueStrategy;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.html.Div;
import org.junit.jupiter.api.Test;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class DataExportImportTest {

    @Test
    void csvEscapesCommasQuotesAndNewlines() {
        assertEquals("", DataExportSupport.csvEscape(null));
        assertEquals("plain", DataExportSupport.csvEscape("plain"));
        assertEquals("\"a,b\"", DataExportSupport.csvEscape("a,b"));
        assertEquals("\"say \"\"hi\"\"\"", DataExportSupport.csvEscape("say \"hi\""));
        assertEquals("\"line1\nline2\"", DataExportSupport.csvEscape("line1\nline2"));
        assertEquals("\"a\rb\"", DataExportSupport.csvEscape("a\rb"));
    }

    @Test
    void parsesRfc4180CsvWithQuotedFieldsAndEdgeCases() {
        String csv = "name,notes,budget\r\n"
                + "\"Alpha, Inc.\",\"Quoted \"\"note\"\"\",250000\r\n"
                + "\r\n"
                + "Beta,Simple";
        List<Map<String, String>> rows = DataImportDialog.parseCsv(csv);
        assertEquals(2, rows.size());
        assertEquals("Alpha, Inc.", rows.get(0).get("name"));
        assertEquals("Quoted \"note\"", rows.get(0).get("notes"));
        assertEquals("250000", rows.get(0).get("budget"));
        assertEquals("Beta", rows.get(1).get("name"));
        assertEquals("", rows.get(1).get("budget"));

        assertTrue(DataImportDialog.parseCsv("only_header").isEmpty());
        assertTrue(DataImportDialog.parseCsv("").isEmpty());
    }

    @Test
    void parsesJsonArrayAndHandlesInvalidJson() {
        String json = "[{\"name\":\"Alpha\",\"budget\":250000},{\"name\":\"Beta\",\"budget\":null}]";
        List<Map<String, String>> rows = DataImportDialog.parseJson(json);
        assertEquals(2, rows.size());
        assertEquals("Alpha", rows.get(0).get("name"));
        assertEquals("250000", rows.get(0).get("budget"));
        assertEquals("", rows.get(1).get("budget"));

        assertTrue(DataImportDialog.parseJson("{not-an-array").isEmpty());
    }

    @Test
    void exportCsvStreamsPagesWithBomAndRespectsSearch() throws Exception {
        try (VaadinTestEnv env = VaadinTestEnv.install()) {
            VortexCrudDataStore<String, Map<String, Object>> store = mock();
            // Return a full page (500) then a partial page (1) to exercise pagination loop
            List<Map<String, Object>> page1 = new ArrayList<>();
            for (int i = 0; i < 500; i++) {
                page1.add(Map.of("name", i == 0 ? "Acme, Inc." : "Item " + i, "count", i));
            }
            when(store.getRecordsFromTableWhereFiltersEqual(eq(List.of()), eq(0), eq(500))).thenReturn(page1);
            when(store.getRecordsFromTableWhereFiltersEqual(eq(List.of()), eq(500), eq(500)))
                    .thenReturn(List.of(Map.of("name", "Last \"Item\"", "count", 500)));

            ListRoute<Map<String, Object>, String, Object> route = buildRoute(store);
            VortexCrudContext<Map<String, Object>, String, Object> context = mockContext();

            byte[] bytes = DataExportSupport.exportCsv(route, List.of(), "", context, new Div());
            assertEquals((byte) 0xEF, bytes[0]);
            assertEquals((byte) 0xBB, bytes[1]);
            assertEquals((byte) 0xBF, bytes[2]);

            String text = new String(bytes, 3, bytes.length - 3, StandardCharsets.UTF_8);
            String[] lines = text.split("\r?\n");
            assertEquals(502, lines.length); // header + 501 rows
            assertEquals("col.name,col.count", lines[0]);
            assertEquals("\"Acme, Inc.\",0", lines[1]);
            assertEquals("\"Last \"\"Item\"\"\",500", lines[501]);

            assertNotNull(DataExportSupport.streamOf(bytes));
        }
    }

    @Test
    void exportJsonUsesSearchWhenPresent() throws Exception {
        try (VaadinTestEnv env = VaadinTestEnv.install()) {
            VortexCrudDataStore<String, Map<String, Object>> store = mock();
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("name", "Alpha");
            row.put("count", null);
            when(store.getRecordsFromTableWhereColumnLikeAndFiltersEqual(eq("name"), eq("Alp"), eq(List.of()), eq(0), eq(500)))
                    .thenReturn(List.of(row));

            ListRoute<Map<String, Object>, String, Object> route = buildRoute(store);
            VortexCrudContext<Map<String, Object>, String, Object> context = mockContext();

            byte[] bytes = DataExportSupport.exportJson(route, List.of(), "Alp", context);
            List<Map<String, Object>> parsed = new ObjectMapper().readValue(bytes, new TypeReference<>() {});
            assertEquals(1, parsed.size());
            assertEquals("Alpha", parsed.get(0).get("name"));
            assertNull(parsed.get(0).get("count"));
        }
    }

    @Test
    void coerceConvertsSupportedTypes() {
        assertEquals("abc", DataImportDialog.coerce("abc", String.class));
        assertEquals("abc", DataImportDialog.coerce("abc", null));
        assertEquals(42, DataImportDialog.coerce("42", Integer.class));
        assertEquals(42, DataImportDialog.coerce("42", int.class));
        assertEquals(99L, DataImportDialog.coerce("99", Long.class));
        assertEquals(99L, DataImportDialog.coerce("99", long.class));
        assertEquals(3.5, DataImportDialog.coerce("3.5", Double.class));
        assertEquals(3.5, DataImportDialog.coerce("3.5", double.class));
        assertEquals(1.5f, DataImportDialog.coerce("1.5", Float.class));
        assertEquals(1.5f, DataImportDialog.coerce("1.5", float.class));
        assertEquals(new BigDecimal("12.34"), DataImportDialog.coerce("12.34", BigDecimal.class));
        assertEquals(true, DataImportDialog.coerce("true", Boolean.class));
        assertEquals(false, DataImportDialog.coerce("false", boolean.class));
        assertEquals(LocalDate.of(2026, 5, 1), DataImportDialog.coerce("2026-05-01", LocalDate.class));
        assertEquals(LocalDateTime.of(2026, 5, 1, 10, 30), DataImportDialog.coerce("2026-05-01T10:30", LocalDateTime.class));
        assertEquals("raw", DataImportDialog.coerce("raw", Object.class));
    }

    @Test
    void importDialogAutoMapsAndInsertsRowsIncludingErrorHandling() {
        try (VaadinTestEnv env = VaadinTestEnv.install()) {
            List<Map<String, Object>> inserted = new ArrayList<>();
            VortexCrudDataStore<String, Map<String, Object>> store = mock();
            when(store.newInstance()).thenAnswer(inv -> new HashMap<String, Object>());
            when(store.insertRecord(any())).thenAnswer(inv -> {
                Map<String, Object> entity = inv.getArgument(0);
                if ("Reject".equals(entity.get("name"))) {
                    throw HookValidationException.ofKey("err.rejected");
                }
                if ("Boom".equals(entity.get("name"))) {
                    throw new IllegalStateException("db down");
                }
                inserted.add(entity);
                return inserted.size();
            });

            ListRoute<Map<String, Object>, String, Object> route = buildRoute(store);
            VortexCrudContext<Map<String, Object>, String, Object> context = mockContext();
            AtomicBoolean completed = new AtomicBoolean(false);

            DataImportDialog<Map<String, Object>, String, Object> dialog =
                    new DataImportDialog<>(route, context, () -> completed.set(true));

            // Empty preview keeps import disabled
            dialog.showPreview(List.of(), List.of("name", "count"), Map.of("name", "col.name", "count", "col.count"), context);

            // Preview with auto-matched technical name ("name") and translated label ("col.count")
            List<Map<String, String>> rows = List.of(
                    Map.of("name", "Alpha", "col.count", "7", "unknown", "x"),
                    Map.of("name", "Reject", "col.count", "1", "unknown", "y"),
                    Map.of("name", "Boom", "col.count", "2", "unknown", "z"),
                    Map.of("name", "Beta", "col.count", "", "unknown", "w")
            );
            dialog.showPreview(rows, List.of("name", "count"), Map.of("name", "col.name", "count", "col.count"), context);

            dialog.runImport(route, context, () -> completed.set(true));
            assertTrue(completed.get());
            assertEquals(2, inserted.size());
            assertEquals("Alpha", inserted.get(0).get("name"));
            assertEquals(7, inserted.get(0).get("count"));
            assertEquals("Beta", inserted.get(1).get("name"));
            assertNull(inserted.get(1).get("count"));
        }
    }

    private ListRoute<Map<String, Object>, String, Object> buildRoute(VortexCrudDataStore<String, Map<String, Object>> store) {
        Map<String, Field<Map<String, Object>, String, Object>> fields = new LinkedHashMap<>();
        fields.put("id", NumericIdField.<Map<String, Object>, String, Object>builder().build());
        fields.put("name", TextField.<Map<String, Object>, String, Object>builder().build());
        fields.put("count", IntegerField.<Map<String, Object>, String, Object>builder().build());
        fields.put("active", CheckboxField.<Map<String, Object>, String, Object>builder().build());
        fields.put("due", DateField.<Map<String, Object>, String, Object>builder().build());

        DataStoreConfig<Map<String, Object>, String, Object> dsConfig = DataStoreConfig.<Map<String, Object>, String, Object>builder()
                .dataStoreInstance(store)
                .fields(fields)
                .build();

        return ListRoute.<Map<String, Object>, String, Object>builder()
                .dataStoreConfig(dsConfig)
                .title("list.title")
                .searchField("name")
                .columns(List.of(
                        FormElement.<Map<String, Object>, String, Object>builder().field("name").label("col.name").build(),
                        FormElement.<Map<String, Object>, String, Object>builder().field("count").label("col.count").build()
                ))
                .build();
    }

    @SuppressWarnings("unchecked")
    private VortexCrudContext<Map<String, Object>, String, Object> mockContext() {
        VortexCrudContext<Map<String, Object>, String, Object> context = mock(VortexCrudContext.class);
        when(context.reflectionService()).thenReturn(new MapReflectionService());
        VortexCrudDataStoreFieldNameResolver<String> resolver = f -> f;
        when(context.fieldNameResolver()).thenReturn(resolver);
        when(context.referenceFieldValueStrategy()).thenReturn(mock(ReferenceFieldValueStrategy.class));
        when(context.dataStoreUtil()).thenReturn(mock(VortexCrudDataStoreUtilStrategy.class));
        return context;
    }
}
