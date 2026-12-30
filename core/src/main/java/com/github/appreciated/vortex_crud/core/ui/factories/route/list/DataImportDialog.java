package com.github.appreciated.vortex_crud.core.ui.factories.route.list;

import com.github.appreciated.vortex_crud.core.config.model.Field;
import com.github.appreciated.vortex_crud.core.config.model.InternalFormElement;
import com.github.appreciated.vortex_crud.core.config.model.ListRoute;
import com.github.appreciated.vortex_crud.core.config.model.fields.NumericIdField;
import com.github.appreciated.vortex_crud.core.config.model.fields.StringIdField;
import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_crud.core.service.VortexCrudContext;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.upload.Upload;
import com.vaadin.flow.server.streams.UploadHandler;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Bulk CSV/JSON import dialog with automatic column-to-field mapping, live preview,
 * and datastore-enforced insertion (running all hooks, validators, and workflows).
 */
final class DataImportDialog<ModelClass, FieldType, RepositoryType> extends Dialog {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final List<Map<String, String>> parsedRows = new ArrayList<>();
    private final Map<String, FieldType> columnMapping = new LinkedHashMap<>();
    private final VerticalLayout previewArea = new VerticalLayout();
    private final Button importBtn;

    DataImportDialog(ListRoute<ModelClass, FieldType, RepositoryType> route,
                     VortexCrudContext<ModelClass, FieldType, RepositoryType> context,
                     Runnable onComplete) {
        setHeaderTitle(getTranslation("list.import.title"));
        setWidth("760px");
        setMaxWidth("95vw");

        Map<FieldType, Field<ModelClass, FieldType, RepositoryType>> fields = route.dataStoreConfig().fields();
        List<FieldType> mappableFields = new ArrayList<>();
        Map<FieldType, String> fieldLabels = new LinkedHashMap<>();
        for (InternalFormElement<FieldType> col : route.columns()) {
            Field<ModelClass, FieldType, RepositoryType> def = fields.get(col.field());
            if (def != null && !(def instanceof NumericIdField) && !(def instanceof StringIdField) && !col.readOnly()) {
                mappableFields.add(col.field());
                fieldLabels.put(col.field(), getTranslation(col.label()));
            }
        }

        previewArea.setPadding(false);
        previewArea.setWidthFull();

        importBtn = new Button(getTranslation("list.import.button"), e -> runImport(route, context, onComplete));
        importBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        importBtn.setEnabled(false);
        Button cancelBtn = new Button(getTranslation("button.cancel.title"), e -> close());
        getFooter().add(cancelBtn, importBtn);

        Upload upload = new Upload(UploadHandler.inMemory((meta, bytes) -> {
            String fileName = meta.fileName() != null ? meta.fileName().toLowerCase(Locale.ROOT) : "";
            String content = new String(bytes, StandardCharsets.UTF_8);
            if (content.startsWith("\uFEFF")) {
                content = content.substring(1);
            }
            List<Map<String, String>> rows = fileName.endsWith(".json") ? parseJson(content) : parseCsv(content);
            getUI().ifPresent(ui -> ui.access(() -> showPreview(rows, mappableFields, fieldLabels, context)));
        }));
        upload.setAcceptedFileTypes(".csv", ".json", "text/csv", "application/json");
        upload.setMaxFiles(1);
        upload.setWidthFull();

        add(new VerticalLayout(upload, previewArea));
    }

    private void showPreview(List<Map<String, String>> rows,
                             List<FieldType> mappableFields,
                             Map<FieldType, String> fieldLabels,
                             VortexCrudContext<ModelClass, FieldType, RepositoryType> context) {
        parsedRows.clear();
        parsedRows.addAll(rows);
        columnMapping.clear();
        previewArea.removeAll();
        importBtn.setEnabled(!rows.isEmpty());
        if (rows.isEmpty()) {
            return;
        }

        List<String> headers = new ArrayList<>(rows.getFirst().keySet());
        Div mappingGrid = new Div();
        mappingGrid.setWidthFull();
        mappingGrid.getStyle()
                .set("display", "grid")
                .set("grid-template-columns", "repeat(auto-fit, minmax(220px, 1fr))")
                .set("gap", "8px");

        for (String header : headers) {
            ComboBox<FieldType> select = new ComboBox<>(header);
            select.setItems(mappableFields);
            select.setItemLabelGenerator(f -> fieldLabels.getOrDefault(f, context.fieldNameResolver().getKeyForFieldType(f)));
            select.setClearButtonVisible(true);
            select.setWidthFull();
            FieldType matched = autoMatch(header, mappableFields, fieldLabels, context);
            if (matched != null) {
                select.setValue(matched);
                columnMapping.put(header, matched);
            }
            select.addValueChangeListener(e -> {
                if (e.getValue() == null) columnMapping.remove(header);
                else columnMapping.put(header, e.getValue());
            });
            mappingGrid.add(select);
        }

        Grid<Map<String, String>> preview = new Grid<>();
        preview.addThemeVariants(GridVariant.LUMO_COMPACT, GridVariant.LUMO_NO_BORDER);
        preview.setAllRowsVisible(true);
        for (String header : headers) {
            preview.addColumn(r -> r.getOrDefault(header, "")).setHeader(header).setAutoWidth(true);
        }
        preview.setItems(rows.subList(0, Math.min(5, rows.size())));

        previewArea.add(new Span(rows.size() + " row(s)"), mappingGrid, preview);
    }

    private FieldType autoMatch(String header, List<FieldType> fields, Map<FieldType, String> labels,
                                VortexCrudContext<ModelClass, FieldType, RepositoryType> context) {
        String norm = header.trim().toLowerCase(Locale.ROOT);
        for (FieldType f : fields) {
            String tech = context.fieldNameResolver().getKeyForFieldType(f).toLowerCase(Locale.ROOT);
            String label = labels.getOrDefault(f, "").toLowerCase(Locale.ROOT);
            if (norm.equals(tech) || norm.equals(label)) {
                return f;
            }
        }
        return null;
    }

    private void runImport(ListRoute<ModelClass, FieldType, RepositoryType> route,
                           VortexCrudContext<ModelClass, FieldType, RepositoryType> context,
                           Runnable onComplete) {
        VortexCrudDataStore<FieldType, ModelClass> store = route.dataStoreInstance();
        ReflectionService<FieldType> reflection = context.reflectionService();
        int imported = 0;
        List<String> errors = new ArrayList<>();

        for (int i = 0; i < parsedRows.size(); i++) {
            Map<String, String> row = parsedRows.get(i);
            try {
                ModelClass entity = store.newInstance();
                for (Map.Entry<String, FieldType> entry : columnMapping.entrySet()) {
                    String raw = row.get(entry.getKey());
                    if (raw == null || raw.isBlank()) {
                        continue;
                    }
                    Field<ModelClass, FieldType, RepositoryType> def = route.dataStoreConfig().fields().get(entry.getValue());
                    Class<?> expectedType = def != null && def.factory() != null && !def.factory().getExpectedJavaTypes().isEmpty()
                            ? def.factory().getExpectedJavaTypes().iterator().next()
                            : String.class;
                    reflection.setValue(entity, entry.getValue(), coerce(raw.trim(), expectedType));
                }
                store.insertRecord(entity);
                imported++;
            } catch (HookValidationException e) {
                errors.add("Row " + (i + 1) + ": " + e.getMessage(this));
            } catch (RuntimeException e) {
                errors.add("Row " + (i + 1) + ": " + Objects.toString(e.getMessage(), e.getClass().getSimpleName()));
            }
        }

        if (onComplete != null) {
            onComplete.run();
        }
        close();
        if (errors.isEmpty()) {
            Notification n = Notification.show(getTranslation("list.import.completed", imported));
            n.addThemeVariants(NotificationVariant.LUMO_SUCCESS);
        } else {
            Notification n = Notification.show(getTranslation("list.import.completed", imported) + " (" + errors.size() + " failed: " + errors.getFirst() + ")");
            n.addThemeVariants(NotificationVariant.LUMO_ERROR);
        }
    }

    private static Object coerce(String raw, Class<?> type) {
        if (type == null || type == String.class) return raw;
        if (type == Integer.class || type == int.class) return Integer.parseInt(raw);
        if (type == Long.class || type == long.class) return Long.parseLong(raw);
        if (type == Double.class || type == double.class) return Double.parseDouble(raw);
        if (type == Float.class || type == float.class) return Float.parseFloat(raw);
        if (type == java.math.BigDecimal.class) return new java.math.BigDecimal(raw);
        if (type == Boolean.class || type == boolean.class) return Boolean.parseBoolean(raw);
        if (type == LocalDate.class) return LocalDate.parse(raw);
        if (type == LocalDateTime.class) return LocalDateTime.parse(raw);
        return raw;
    }

    static List<Map<String, String>> parseJson(String content) {
        try {
            List<Map<String, Object>> raw = MAPPER.readValue(content, new TypeReference<>() {});
            List<Map<String, String>> result = new ArrayList<>();
            for (Map<String, Object> item : raw) {
                Map<String, String> row = new LinkedHashMap<>();
                item.forEach((k, v) -> row.put(k, v != null ? v.toString() : ""));
                result.add(row);
            }
            return result;
        } catch (Exception e) {
            return List.of();
        }
    }

    static List<Map<String, String>> parseCsv(String content) {
        List<List<String>> lines = new ArrayList<>();
        List<String> current = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < content.length(); i++) {
            char c = content.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < content.length() && content.charAt(i + 1) == '"') {
                        cell.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    cell.append(c);
                }
            } else if (c == '"') {
                inQuotes = true;
            } else if (c == ',') {
                current.add(cell.toString());
                cell.setLength(0);
            } else if (c == '\r') {
                // skip CR
            } else if (c == '\n') {
                current.add(cell.toString());
                cell.setLength(0);
                if (!current.stream().allMatch(String::isEmpty)) {
                    lines.add(current);
                }
                current = new ArrayList<>();
            } else {
                cell.append(c);
            }
        }
        if (cell.length() > 0 || !current.isEmpty()) {
            current.add(cell.toString());
            if (!current.stream().allMatch(String::isEmpty)) {
                lines.add(current);
            }
        }
        if (lines.size() < 2) {
            return List.of();
        }
        List<String> headers = lines.getFirst();
        List<Map<String, String>> rows = new ArrayList<>();
        for (int r = 1; r < lines.size(); r++) {
            List<String> values = lines.get(r);
            Map<String, String> row = new LinkedHashMap<>();
            for (int c = 0; c < headers.size(); c++) {
                row.put(headers.get(c).trim(), c < values.size() ? values.get(c) : "");
            }
            rows.add(row);
        }
        return rows;
    }
}
