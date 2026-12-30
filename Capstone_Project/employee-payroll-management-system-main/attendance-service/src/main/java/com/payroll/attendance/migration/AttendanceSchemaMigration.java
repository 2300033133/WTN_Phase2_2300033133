package com.payroll.attendance.migration;

import org.flywaydb.core.Flyway;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Map;
import java.util.Set;

public final class AttendanceSchemaMigration {

    private static final Set<String> REQUIRED_COLUMNS = Set.of(
            "id", "employee_id", "attendance_date", "check_in_time", "check_out_time", "status");
    private static final Set<String> NEW_TABLES = Set.of(
            "leave_attendance_outbox", "attendance_event_inbox", "attendance_ownership_epoch");
    private static final String HISTORY_TABLE = "flyway_schema_history";

    private AttendanceSchemaMigration() {
    }

    public static void main(String[] args) throws SQLException {
        Map<String, String> environment = System.getenv();
        String jdbcUrl = required(environment, "ATTENDANCE_MIGRATION_JDBC_URL");
        String username = required(environment, "ATTENDANCE_MIGRATION_USERNAME");
        String password = required(environment, "ATTENDANCE_MIGRATION_PASSWORD");

        boolean historyExists = verifyExistingAttendanceSchema(jdbcUrl, username, password);

        Flyway flyway = Flyway.configure()
                .dataSource(jdbcUrl, username, password)
                .locations("classpath:db/migration")
                .baselineVersion("0")
                .baselineDescription("Existing employee_payroll schema")
                .validateMigrationNaming(true)
                .load();
        if (!historyExists) {
            flyway.baseline();
        }
        flyway.migrate();
    }

    private static boolean verifyExistingAttendanceSchema(
            String jdbcUrl,
            String username,
            String password) throws SQLException {
        try (Connection connection = DriverManager.getConnection(jdbcUrl, username, password)) {
            DatabaseMetaData metadata = connection.getMetaData();
            Set<String> columns = readColumns(metadata, "attendance");
            if (!columns.containsAll(REQUIRED_COLUMNS)) {
                throw new IllegalStateException(
                        "Existing attendance table is missing required columns; migration was not run");
            }

            if (!hasEmployeeDateUniqueKey(metadata, connection.getCatalog())) {
                throw new IllegalStateException(
                        "Existing attendance table is missing its employee/date unique key; migration was not run");
            }
            if (!hasEmployeeForeignKey(metadata, connection.getCatalog())) {
                throw new IllegalStateException(
                        "Existing attendance table is missing its employees foreign key; migration was not run");
            }

            boolean historyExists = tableExists(metadata, connection.getCatalog(), HISTORY_TABLE);
            boolean migrationApplied = historyExists && hasSuccessfulMigration(connection);
            boolean anyMigrationTableExists = false;
            boolean allMigrationTablesExist = true;
            for (String table : NEW_TABLES) {
                boolean exists = tableExists(metadata, connection.getCatalog(), table);
                anyMigrationTableExists |= exists;
                allMigrationTablesExist &= exists;
            }
            if (anyMigrationTableExists && !migrationApplied) {
                throw new IllegalStateException(
                        "AttendanceService migration tables exist without a successful V1 Flyway history entry");
            }
            if (migrationApplied && !allMigrationTablesExist) {
                throw new IllegalStateException(
                        "Successful V1 Flyway history exists, but one or more migration tables are missing");
            }
            return historyExists;
        }
    }

    private static boolean tableExists(DatabaseMetaData metadata, String catalog, String tableName)
            throws SQLException {
        try (ResultSet result = metadata.getTables(catalog, null, tableName, new String[]{"TABLE"})) {
            return result.next();
        }
    }

    private static boolean hasSuccessfulMigration(Connection connection) throws SQLException {
        String query = "SELECT COUNT(*) FROM flyway_schema_history "
                + "WHERE version = '1' AND script = 'V1__attendance_event_ownership.sql' AND success = 1";
        try (PreparedStatement statement = connection.prepareStatement(query);
             ResultSet result = statement.executeQuery()) {
            return result.next() && result.getInt(1) == 1;
        }
    }

    private static Set<String> readColumns(DatabaseMetaData metadata, String tableName) throws SQLException {
        java.util.HashSet<String> columns = new java.util.HashSet<>();
        try (ResultSet result = metadata.getColumns(null, null, tableName, null)) {
            while (result.next()) {
                columns.add(result.getString("COLUMN_NAME").toLowerCase(java.util.Locale.ROOT));
            }
        }
        return columns;
    }

    private static boolean hasEmployeeDateUniqueKey(DatabaseMetaData metadata, String catalog) throws SQLException {
        java.util.Map<String, Set<String>> uniqueIndexes = new java.util.HashMap<>();
        try (ResultSet indexes = metadata.getIndexInfo(catalog, null, "attendance", true, false)) {
            while (indexes.next()) {
                String indexName = indexes.getString("INDEX_NAME");
                String columnName = indexes.getString("COLUMN_NAME");
                if (indexName != null && columnName != null) {
                    uniqueIndexes.computeIfAbsent(indexName, ignored -> new java.util.HashSet<>())
                            .add(columnName.toLowerCase(java.util.Locale.ROOT));
                }
            }
        }
        return uniqueIndexes.values().stream()
                .anyMatch(columns -> columns.equals(Set.of("employee_id", "attendance_date")));
    }

    private static boolean hasEmployeeForeignKey(DatabaseMetaData metadata, String catalog) throws SQLException {
        try (ResultSet keys = metadata.getImportedKeys(catalog, null, "attendance")) {
            while (keys.next()) {
                if ("employee_id".equalsIgnoreCase(keys.getString("FKCOLUMN_NAME"))
                        && "employees".equalsIgnoreCase(keys.getString("PKTABLE_NAME"))) {
                    return true;
                }
            }
        }
        return false;
    }

    private static String required(Map<String, String> environment, String name) {
        String value = environment.get(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(name + " must be configured to run the attendance migration");
        }
        return value;
    }
}
