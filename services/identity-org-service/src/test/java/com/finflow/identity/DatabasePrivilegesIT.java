package com.finflow.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;

import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class DatabasePrivilegesIT extends AbstractPostgresIT {

    private static final String INSUFFICIENT_PRIVILEGE = "42501";

    @Autowired
    private DataSource applicationDataSource;

    @Test
    void applicationConnectsAsRuntimeRoleWithoutRlsBypass() throws SQLException {
        try (Connection app = applicationDataSource.getConnection()) {
            assertThat(queryString(app, "SELECT current_user")).isEqualTo("identity_app");
            assertThat(queryString(app,
                    "SELECT (rolsuper OR rolbypassrls)::text FROM pg_roles WHERE rolname = current_user"))
                    .isEqualTo("false");
        }
    }

    @Test
    void migrationsRunAsMigratorRole() throws SQLException {
        try (Connection app = applicationDataSource.getConnection()) {
            assertThat(queryString(app,
                    "SELECT pg_get_userbyid(proowner) FROM pg_proc WHERE proname = 'current_org'"))
                    .isEqualTo("identity_migrator");
        }
    }

    @Test
    void runtimeRoleCannotCreateTables() throws SQLException {
        try (Connection app = applicationDataSource.getConnection()) {
            assertDenied(app, "CREATE TABLE not_allowed (id int)");
        }
    }

    @Test
    void runtimeRoleCannotAlterOrDropTables() throws SQLException {
        try (Connection migrator = connect("identity", "identity_migrator");
                Connection app = applicationDataSource.getConnection()) {
            execute(migrator, "CREATE TABLE privilege_probe (id int)");
            try {
                assertDenied(app, "ALTER TABLE privilege_probe ADD COLUMN extra int");
                assertDenied(app, "DROP TABLE privilege_probe");
            } finally {
                execute(migrator, "DROP TABLE privilege_probe");
            }
        }
    }

    @Test
    void runtimeRoleCannotConnectToFinanceDatabase() {
        assertThatThrownBy(() -> connect("finance", "identity_app").close())
                .isInstanceOfSatisfying(SQLException.class,
                        e -> assertThat(e.getSQLState()).isEqualTo(INSUFFICIENT_PRIVILEGE));
    }

    @Test
    void currentOrgIsScopedToTheTransaction() throws SQLException {
        String organizationId = UUID.randomUUID().toString();
        try (Connection app = connect("identity", "identity_app")) {
            app.setAutoCommit(false);
            assertThat(queryString(app, "SELECT current_org()::text")).isNull();
            queryString(app, "SELECT set_config('app.org_id', '" + organizationId + "', true)");
            assertThat(queryString(app, "SELECT current_org()::text")).isEqualTo(organizationId);
            app.commit();
            assertThat(queryString(app, "SELECT current_org()::text")).isNull();
        }
    }

    private static Connection connect(String database, String user) throws SQLException {
        return DriverManager.getConnection(jdbcUrl(database), user, TEST_PASSWORD);
    }

    private static void assertDenied(Connection connection, String sql) {
        assertThatThrownBy(() -> execute(connection, sql))
                .isInstanceOfSatisfying(SQLException.class,
                        e -> assertThat(e.getSQLState()).isEqualTo(INSUFFICIENT_PRIVILEGE));
    }

    private static void execute(Connection connection, String sql) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    private static String queryString(Connection connection, String sql) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery(sql)) {
            result.next();
            return result.getString(1);
        }
    }
}
