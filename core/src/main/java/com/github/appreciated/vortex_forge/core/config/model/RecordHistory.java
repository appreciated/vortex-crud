package com.github.appreciated.vortex_forge.core.config.model;

import com.github.appreciated.vortex_forge.core.annotation.UsesI18nKeys;
import lombok.NonNull;
import tools.jackson.databind.json.JsonMapper;

import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The changes of the records of one datastore in an {@link AuditLog}. */
@UsesI18nKeys({"history.title", "history.close", "history.empty", "history.more", "history.system", "history.via-api-key", "history.created", "history.updated",
        "history.deleted", "history.restored", "history.purged", "history.changed", "history.other-fields", "history.bytes",
        "history.yes", "history.no"})
public final class RecordHistory<ModelClass> implements RecordChangeHook<ModelClass> {
    private static final JsonMapper JSON = JsonMapper.shared();

    private final AuditLog<?, ?, ?> auditLog;
    private final String table;
    private final Set<String> hiddenFields;

    RecordHistory(AuditLog<?, ?, ?> auditLog, @NonNull String table) {
        this(auditLog, table, Set.of());
    }

    private RecordHistory(AuditLog<?, ?, ?> auditLog, String table, Set<String> hiddenFields) {
        this.auditLog = auditLog;
        this.table = table;
        this.hiddenFields = hiddenFields;
    }

    /**
     * Only records that these fields have changed, but not their values. Necessary for passwords and other secrets.
     *
     * @param names of the columns (jOOQ) or properties (JPA)
     */
    public RecordHistory<ModelClass> withoutValuesOf(String... names) {
        Set<String> hidden = new HashSet<>(hiddenFields);
        hidden.addAll(List.of(names));
        return new RecordHistory<>(auditLog, table, Set.copyOf(hidden));
    }

    public boolean hidesValuesOf(String name) {
        return hiddenFields.contains(name);
    }

    public AuditLog<?, ?, ?> auditLog() {
        return auditLog;
    }

    @Override
    public void execute(RecordChange<ModelClass> change) {
        write(auditLog, change);
    }

    private <Entry, FieldType> void write(AuditLog<Entry, FieldType, ?> log, RecordChange<ModelClass> change) {
        var dataStore = log.dataStoreConfig().dataStoreInstance();
        var reflection = log.reflectionService();
        Entry entry = dataStore.newInstance();
        reflection.setValue(entry, log.tableField(), table);
        reflection.setValue(entry, log.recordField(), String.valueOf(change.id()));
        reflection.setValue(entry, log.typeField(), change.type().name());
        reflection.setValue(entry, log.changesField(), JSON.writeValueAsString(changes(change)));
        reflection.setValue(entry, log.timeField(), java.time.LocalDateTime.now());
        reflection.setValue(entry, log.userField(), log.user().get());
        if (log.apiKeyField() != null) {
            reflection.setValue(entry, log.apiKeyField(), log.apiKey().get());
        }
        dataStore.insertRecord(entry);
    }

    private Map<String, Map<String, Object>> changes(RecordChange<ModelClass> change) {
        Map<String, Map<String, Object>> changes = new LinkedHashMap<>();
        for (String name : change.changedFields()) {
            Map<String, Object> values = new LinkedHashMap<>();
            if (!hidesValuesOf(name)) {
                values.put("from", json(change.before().get(name)));
                values.put("to", json(change.after().get(name)));
            }
            changes.put(name, values);
        }
        return changes;
    }

    private static Object json(Object value) {
        return switch (value) {
            case null -> null;
            case Number number -> number;
            case Boolean bool -> bool;
            // The content of files would only bloat the table
            case byte[] bytes -> Map.of("bytes", bytes.length);
            case Collection<?> items -> items.stream().map(RecordHistory::json).toList();
            case Enum<?> constant -> constant.name();
            case Object array when array.getClass().isArray() -> {
                List<Object> items = new ArrayList<>();
                for (int i = 0; i < Array.getLength(array); i++) {
                    items.add(json(Array.get(array, i)));
                }
                yield items;
            }
            default -> value.toString();
        };
    }

    /** The latest entries of a record, starting with the newest. */
    public List<Object> entries(Object recordId, int limit) {
        return read(auditLog, recordId, limit);
    }

    @SuppressWarnings("unchecked")
    private <Entry, FieldType> List<Object> read(AuditLog<Entry, FieldType, ?> log, Object recordId, int limit) {
        var dataStore = log.dataStoreConfig().dataStoreInstance();
        return (List<Object>) dataStore.getLastRecordsWhereFiltersEqual(List.of(
                new StaticRouteFilter<>(log.tableField(), table),
                new StaticRouteFilter<>(log.recordField(), String.valueOf(recordId))), dataStore.getIdField(), limit);
    }

    /** The changes stored in an entry by field. A change without {@code from} and {@code to} has hidden values. */
    @SuppressWarnings("unchecked")
    public static Map<String, Map<String, Object>> changes(String json) {
        return json == null || json.isBlank() ? Map.of() : JSON.readValue(json, LinkedHashMap.class);
    }
}
