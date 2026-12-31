package com.github.appreciated.vortex_forge.performance;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.Set;

/**
 * Finds references without an index. Listing the records of a parent and deleting it then reads the whole table.
 */
class DatabaseChecks {

    /** @return the name of the database */
    static String run(DataSource dataSource, Report report) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            DatabaseMetaData metaData = connection.getMetaData();
            for (String table : TestData.tables(connection)) {
                Set<String> indexed = new HashSet<>();
                try (ResultSet indexes = metaData.getIndexInfo(null, null, table, false, true)) {
                    while (indexes.next()) {
                        if (indexes.getShort("ORDINAL_POSITION") == 1) {
                            indexed.add(indexes.getString("COLUMN_NAME"));
                        }
                    }
                }
                try (ResultSet references = metaData.getImportedKeys(null, null, table)) {
                    while (references.next()) {
                        String column = references.getString("FKCOLUMN_NAME");
                        if (references.getShort("KEY_SEQ") == 1 && indexed.add(column)) {
                            report.finding(table + "." + column, "refers to another table but has no index");
                        }
                    }
                }
            }
            return metaData.getDatabaseProductName() + " " + metaData.getDatabaseMajorVersion();
        }
    }
}
