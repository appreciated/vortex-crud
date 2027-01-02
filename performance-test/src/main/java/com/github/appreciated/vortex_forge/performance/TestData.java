package com.github.appreciated.vortex_forge.performance;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Copies the sample data of an example until its database has a certain size. The copies belong to
 * all records of the parent tables, and their times are spread over some years. Tables shown in a
 * calendar are spread so that every week has a realistic number of entries. With several tenants, copies
 * only refer to records of their own one, and each tenant has that number of entries.
 */
class TestData {

    /** Copies of these would change the application, for example its forms, instead of its amount of data. */
    private static final Pattern DEFINITIONS = Pattern.compile(
            "sqlite_.*|databasechangelog.*|roles|user_roles|membership|invitation|custom_field_definition|workflow_transition|settings|email_templates", Pattern.CASE_INSENSITIVE);
    private static final int DAYS = 4 * 365;
    /** More than that is unrealistic, even for a business with many employees. */
    private static final int CALENDAR_ENTRIES_PER_WEEK = 200;
    /** Every 50th copy belongs to the same records as the original, so that the signed-in user has many records too. */
    private static final int KEPT_REFERENCES = 50;
    /** Tables that refer to this one belong to a tenant. */
    private static final String TENANTS = "company";
    /** Stays the same for any amount of data, because a growing application also has more records per tenant. */
    private static final int TENANT_COUNT = 50;

    private final Connection connection;
    private final Statement statement;
    private final DatabaseMetaData metaData;
    private final int rows;
    private final Map<String, Calendar> calendars;
    private final Map<String, Integer> counts = new TreeMap<>();

    /** @param end the column with the end of an entry, or null */
    record Calendar(String table, String start, String end) {
    }

    /** @return the number of rows by table */
    static Map<String, Integer> growTo(DataSource dataSource, int megabytes, Collection<Calendar> shown) throws SQLException {
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            Map<String, Calendar> calendars = shown.stream()
                    .collect(Collectors.toMap(Calendar::table, Function.identity(), (first, second) -> first));
            TestData data = new TestData(connection, statement, 0, calendars);
            double size = data.megabytes();
            double rows = 1000;
            for (int round = 0; round < 8 && size < megabytes * 0.95; round++) {
                data = new TestData(connection, statement, (int) rows, calendars);
                for (String table : tables(connection)) {
                    data.fill(table);
                }
                size = data.megabytes();
                rows = Math.max(rows, Collections.max(data.counts.values())) * Math.clamp(megabytes / size, 1.05, 20);
            }
            statement.execute(data.isPostgres() ? "VACUUM ANALYZE" : "ANALYZE");
            for (Map.Entry<String, Integer> table : data.counts.entrySet()) {
                table.setValue(data.number("SELECT count(*) FROM " + quoted(table.getKey())));
            }
            return data.counts;
        }
    }

    private int megabytes() throws SQLException {
        return number(isPostgres() ? "SELECT pg_database_size(current_database()) / 1048576"
                : "SELECT page_count * page_size / 1048576 FROM pragma_page_count(), pragma_page_size()");
    }

    static List<String> tables(Connection connection) throws SQLException {
        return values(connection.getMetaData().getTables(null, connection.getSchema(), "%", new String[]{"TABLE"}), "TABLE_NAME");
    }

    private TestData(Connection connection, Statement statement, int rows, Map<String, Calendar> calendars) throws SQLException {
        this.connection = connection;
        this.statement = statement;
        this.metaData = connection.getMetaData();
        this.rows = rows;
        this.calendars = calendars;
    }

    /** Fills the parent tables first, so that the copies can refer to their new records. */
    private void fill(String table) throws SQLException {
        if (DEFINITIONS.matcher(table).matches() || counts.containsKey(table)) {
            return;
        }
        int count = number("SELECT count(*) FROM " + quoted(table));
        counts.put(table, count);
        int rows = table.equals(TENANTS) ? Math.min(this.rows, TENANT_COUNT) : this.rows;
        Map<String, String> parents = new HashMap<>();
        try (ResultSet references = metaData.getImportedKeys(null, null, table)) {
            while (references.next()) {
                parents.put(references.getString("FKCOLUMN_NAME"), references.getString("PKTABLE_NAME"));
            }
        }
        for (String parent : parents.values()) {
            fill(parent);
        }
        List<String> primaryKey = values(metaData.getPrimaryKeys(null, null, table), "COLUMN_NAME");
        if (primaryKey.size() != 1) {
            return;
        }
        if (count == 0 && insertFirst(table, primaryKey.getFirst(), parents)) {
            count = 1;
        }
        String tenantColumn = tenantColumn(table);
        if (tenantColumn != null && count < rows) {
            for (String parent : Set.copyOf(parents.values())) {
                numberByTenant(parent);
            }
        }
        String copy = copyStatement(table, primaryKey.getFirst(), parents, tenantColumn);
        while (copy != null && count > 0 && count < rows) {
            int missing = Math.min(count, rows - count);
            int added = statement.executeUpdate(copy + " LIMIT " + missing + " ON CONFLICT DO NOTHING");
            count += added;
            if (added < missing / 10 + 1) {
                break;
            }
        }
        counts.put(table, count);
    }

    /**
     * The number of days that a copy takes place earlier. In a calendar the copies follow one after the other, from two
     * years before the first entry on, and keep their weekday. A week shows the same number of entries in any amount of
     * data that way. Entries that last longer are visible in more weeks, so fewer of them start in each.
     */
    private String daysEarlier(String table, String primaryKey, String id) throws SQLException {
        Calendar calendar = calendars.get(table);
        if (calendar == null) {
            return "(" + id + " * 7919 % " + DAYS + ")";
        }
        String start = quoted(calendar.start());
        String end = calendar.end() == null ? start : "coalesce(" + quoted(calendar.end()) + ", " + start + ")";
        int duration = number("SELECT avg(" + days(start, end) + ") FROM " + quoted(table));
        String first = "(SELECT " + start + " FROM " + quoted(table) + " ORDER BY " + quoted(primaryKey) + " LIMIT 1)";
        int entries = CALENDAR_ENTRIES_PER_WEEK * (tenantColumn(table) == null ? 1 : TENANT_COUNT);
        String week = "(" + id + " + " + maximum(primaryKey, table) + ") * " + (duration + 7) + " / " + 7 * entries;
        return "((104 - " + week + " - " + days(start, first) + " / 7) * 7)";
    }

    private String days(String from, String to) throws SQLException {
        return isPostgres() ? "(CAST(" + to + " AS date) - CAST(" + from + " AS date))"
                : "CAST(julianday(" + to + ") - julianday(" + from + ") AS INTEGER)";
    }

    /** For tables without sample data. Columns that may be empty stay so, unless they refer to another table. */
    private boolean insertFirst(String table, String primaryKey, Map<String, String> parents) throws SQLException {
        Map<String, String> values = new LinkedHashMap<>();
        try (ResultSet columns = metaData.getColumns(null, null, table, "%")) {
            while (columns.next()) {
                String name = columns.getString("COLUMN_NAME");
                boolean required = columns.getInt("NULLABLE") == DatabaseMetaData.columnNoNulls && columns.getString("COLUMN_DEF") == null;
                if (parents.containsKey(name)) {
                    values.put(name, "(SELECT min(" + quoted(uniqueKey(parents.get(name))) + ") FROM " + quoted(parents.get(name)) + ")");
                } else if (required && !name.equals(primaryKey)) {
                    values.put(name, switch (columns.getInt("DATA_TYPE")) {
                        case Types.VARCHAR, Types.CHAR, Types.LONGVARCHAR -> "'Sample'";
                        case Types.TIMESTAMP -> "CURRENT_TIMESTAMP";
                        case Types.DATE -> "CURRENT_DATE";
                        case Types.BIT, Types.BOOLEAN -> "false";
                        default -> "1";
                    });
                }
            }
        }
        try {
            return statement.executeUpdate("INSERT INTO " + quoted(table) + " (" + values.keySet().stream().map(TestData::quoted)
                    .collect(Collectors.joining(", ")) + ") VALUES (" + String.join(", ", values.values()) + ")") == 1;
        } catch (SQLException e) {
            System.out.println("No data for " + table + ": " + e.getMessage());
            return false;
        }
    }

    private String uniqueKey(String table) throws SQLException {
        return values(metaData.getPrimaryKeys(null, null, table), "COLUMN_NAME").getFirst();
    }

    /** Null for keys that aren't numbers. Copies that violate a rule, for example of a unique index, are skipped. */
    private String copyStatement(String table, String primaryKey, Map<String, String> parents, String tenantColumn) throws SQLException {
        String id = "CAST(" + quoted(table) + "." + quoted(primaryKey) + " AS BIGINT)";
        Set<String> unique = uniqueColumns(table, primaryKey, parents.keySet());
        String daysEarlier = daysEarlier(table, primaryKey, id);
        Map<String, String> values = new LinkedHashMap<>();
        try (ResultSet columns = metaData.getColumns(null, null, table, "%")) {
            while (columns.next()) {
                String name = columns.getString("COLUMN_NAME");
                String type = columns.getString("TYPE_NAME").toUpperCase();
                boolean text = type.contains("CHAR") || type.contains("TEXT");
                if (name.equals(primaryKey)) {
                    if (text) {
                        return null;
                    }
                } else if (name.equals(tenantColumn)) {
                    values.put(name, tenantOfCopy(name, id, maximum(primaryKey, table)));
                } else if (tenantColumn != null && parents.containsKey(name) && tenantColumn(parents.get(name)) != null) {
                    values.put(name, referenceOfTenant(name, id, maximum(primaryKey, table), parents.get(name), tenantColumn));
                } else if (parents.containsKey(name)) {
                    values.put(name, reference(name, id, maximum(primaryKey, table), parents.get(name)));
                } else if (unique.contains(name)) {
                    values.put(name, text
                            ? "substr(" + quoted(name) + ", 1, " + Math.max(1, columns.getInt("COLUMN_SIZE") - 10) + ") || '-' || (" + id + " + " + maximum(primaryKey, table) + ")"
                            : quoted(name) + " + " + maximum(name, table));
                } else if (isPostgres() && Set.of(Types.TIMESTAMP, Types.DATE).contains(columns.getInt("DATA_TYPE"))) {
                    values.put(name, quoted(name) + " - " + daysEarlier + " * interval '1 day'");
                } else if (!isPostgres() && (type.equals("DATE") || type.startsWith("TIMESTAMP") || type.startsWith("DATETIME"))) {
                    // The format that the SQLite driver reads, also for dates without a time
                    values.put(name, "strftime('%Y-%m-%d %H:%M:%f', " + quoted(name) + ", -" + daysEarlier + " || ' days')");
                } else {
                    values.put(name, quoted(name));
                }
            }
        }
        return "INSERT INTO " + quoted(table) + " (" + values.keySet().stream().map(TestData::quoted).collect(Collectors.joining(", "))
                + ") SELECT " + String.join(", ", values.values()) + " FROM " + quoted(table)
                + " WHERE true ORDER BY " + quoted(table) + "." + quoted(primaryKey);
    }

    /** The primes keep the references of a row from always belonging to parents with the same number. */
    private String reference(String column, String id, String highestId, String parent) throws SQLException {
        List<String> parentKey = values(metaData.getPrimaryKeys(null, null, parent), "COLUMN_NAME");
        if (parentKey.size() != 1 || !counts.containsKey(parent)) {
            return quoted(column);
        }
        String key = quoted(parentKey.getFirst());
        int last = number("SELECT CASE WHEN min(" + key + ") = 1 AND max(" + key + ") = count(*) THEN count(*) ELSE 0 END FROM " + quoted(parent));
        if (last == 0) {
            return quoted(column);
        }
        int prime = List.of(7919, 104729, 15485863).get(Math.floorMod(column.hashCode(), 3));
        return "CASE WHEN " + quoted(column) + " IS NULL OR " + id + " % " + KEPT_REFERENCES + " = 0 THEN " + quoted(column)
                + " ELSE 1 + (" + id + " + " + highestId + ") * " + prime + " % " + last + " END";
    }

    /** Null if the records of the table don't belong to a tenant. */
    private String tenantColumn(String table) throws SQLException {
        try (ResultSet references = metaData.getImportedKeys(null, null, table)) {
            while (references.next()) {
                if (references.getString("PKTABLE_NAME").equals(TENANTS)) {
                    return references.getString("FKCOLUMN_NAME");
                }
            }
        }
        return null;
    }

    private static String tenantOfCopy(String column, String id, String highestId) {
        return "CASE WHEN " + id + " % " + KEPT_REFERENCES + " = 0 THEN " + quoted(column)
                + " ELSE 1 + (" + id + " + " + highestId + ") % " + TENANT_COUNT + " END";
    }

    /** Numbers the records of each tenant from 0, so that a copy finds one of its own tenant without searching. */
    private void numberByTenant(String parent) throws SQLException {
        String tenant = tenantColumn(parent);
        if (tenant == null) {
            return;
        }
        String numbered = quoted("numbered_" + parent);
        statement.execute("DROP TABLE IF EXISTS " + numbered);
        statement.execute("CREATE TEMPORARY TABLE " + numbered + " AS SELECT " + quoted(tenant) + " AS tenant, " + quoted(uniqueKey(parent)) + " AS id, "
                + "row_number() OVER (PARTITION BY " + quoted(tenant) + " ORDER BY " + quoted(uniqueKey(parent)) + ") - 1 AS position, "
                + "count(*) OVER (PARTITION BY " + quoted(tenant) + ") AS total FROM " + quoted(parent));
        statement.execute("CREATE INDEX " + quoted("idx_numbered_" + parent) + " ON " + numbered + " (tenant, position)");
        statement.execute("ANALYZE " + numbered);
    }

    private String referenceOfTenant(String column, String id, String highestId, String parent, String tenantColumn) {
        String numbered = quoted("numbered_" + parent);
        String ofTenant = " FROM " + numbered + " n WHERE n.tenant = " + tenantOfCopy(tenantColumn, id, highestId) + " AND n.position = ";
        int prime = List.of(7919, 104729, 15485863).get(Math.floorMod(column.hashCode(), 3));
        // Divided, because the remainder already decides on the tenant
        return "CASE WHEN " + quoted(column) + " IS NULL OR " + id + " % " + KEPT_REFERENCES + " = 0 THEN " + quoted(column)
                + " ELSE (SELECT n.id" + ofTenant + "(" + id + " + " + highestId + ") / " + TENANT_COUNT + " * " + prime
                + " % (SELECT n.total" + ofTenant + "0)) END";
    }

    /** One column for each unique index. References change anyway. */
    private Set<String> uniqueColumns(String table, String primaryKey, Collection<String> references) throws SQLException {
        Map<String, List<String>> indexes = new HashMap<>();
        try (ResultSet index = metaData.getIndexInfo(null, null, table, true, true)) {
            while (index.next()) {
                // SQLite also returns the other indexes
                if (index.getString("COLUMN_NAME") != null && !index.getBoolean("NON_UNIQUE")) {
                    indexes.computeIfAbsent(index.getString("INDEX_NAME"), name -> new ArrayList<>()).add(index.getString("COLUMN_NAME"));
                }
            }
        }
        Set<String> unique = new HashSet<>();
        for (List<String> columns : indexes.values()) {
            if (!columns.equals(List.of(primaryKey))) {
                columns.stream().filter(column -> !references.contains(column)).findFirst().ifPresent(unique::add);
            }
        }
        return unique;
    }

    private boolean isPostgres() throws SQLException {
        return metaData.getDatabaseProductName().equals("PostgreSQL");
    }

    private int number(String query) throws SQLException {
        try (Statement single = connection.createStatement(); ResultSet result = single.executeQuery(query)) {
            result.next();
            return result.getInt(1);
        }
    }

    private static String maximum(String column, String table) {
        return "(SELECT max(" + quoted(column) + ") FROM " + quoted(table) + ")";
    }

    private static List<String> values(ResultSet result, String column) throws SQLException {
        List<String> values = new ArrayList<>();
        try (result) {
            while (result.next()) {
                values.add(result.getString(column));
            }
        }
        return values;
    }

    private static String quoted(String name) {
        return '"' + name + '"';
    }
}
