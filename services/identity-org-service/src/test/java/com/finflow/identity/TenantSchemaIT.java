package com.finflow.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Tenant isolation, append-only audit and pre-login lookups (FR-ORG-007, FR-AUDIT-004). */
class TenantSchemaIT extends AbstractPostgresIT {

    private static final String INSUFFICIENT_PRIVILEGE = "42501";
    private static final String UNIQUE_VIOLATION = "23505";
    private static final String FOREIGN_KEY_VIOLATION = "23503";
    private static final String CHECK_VIOLATION = "23514";
    private static final String APPEND_ONLY = "23001";

    private static final String INSERT_ORGANIZATION =
            "INSERT INTO organization (id, legal_name, address, state_code) VALUES (?, 'Test Org', 'Ahmedabad', '24')";
    private static final String INSERT_BRANCH =
            "INSERT INTO branch (id, organization_id, code, name, address, head_office) VALUES (?, ?, ?, 'Main', 'Ahmedabad', ?)";
    private static final String INSERT_USER =
            "INSERT INTO app_user (id, organization_id, email, full_name, status, branch_id) VALUES (?, ?, ?, 'Test User', 'INVITED', ?)";
    private static final String INSERT_AUDIT =
            "INSERT INTO audit_log (id, organization_id, action, outcome, correlation_id, service_name) "
                    + "VALUES (?, ?, ?, ?, 'test', 'identity-org-service')";

    private Connection app;

    @BeforeEach
    void connect() throws SQLException {
        app = DriverManager.getConnection(jdbcUrl("identity"), "identity_app", TEST_PASSWORD);
        app.setAutoCommit(false);
    }

    @AfterEach
    void rollBack() throws SQLException {
        app.rollback();
        app.close();
    }

    @Test
    void tenantSeesOnlyItsOwnRows() throws SQLException {
        Tenant first = createTenant();
        Tenant second = createTenant();

        useTenant(first.organizationId());

        assertThat(strings("SELECT id::text FROM organization")).containsExactly(first.organizationId().toString());
        assertThat(strings("SELECT id::text FROM app_user")).containsExactly(first.userId().toString());
        assertThat(strings("SELECT id::text FROM app_user WHERE id = ?", second.userId())).isEmpty();
    }

    @Test
    void noRowsAreVisibleWithoutATenant() throws SQLException {
        createTenant();
        useTenant(null);

        assertThat(strings("SELECT id::text FROM organization")).isEmpty();
        assertThat(strings("SELECT id::text FROM app_user")).isEmpty();
    }

    @Test
    void cannotWriteIntoAnotherTenant() throws SQLException {
        Tenant first = createTenant();
        Tenant second = createTenant();
        useTenant(first.organizationId());

        assertFails(INSUFFICIENT_PRIVILEGE, INSERT_BRANCH, UUID.randomUUID(), second.organizationId(), "B2", false);
    }

    @Test
    void cannotReferenceAnotherTenantsBranch() throws SQLException {
        Tenant first = createTenant();
        Tenant second = createTenant();
        useTenant(first.organizationId());

        assertFails(FOREIGN_KEY_VIOLATION, INSERT_USER,
                UUID.randomUUID(), first.organizationId(), newEmail(), second.branchId());
    }

    @Test
    void emailIsUniqueAcrossTenantsIgnoringCase() throws SQLException {
        Tenant first = createTenant();
        Tenant second = createTenant();
        useTenant(second.organizationId());

        assertFails(UNIQUE_VIOLATION, INSERT_USER,
                UUID.randomUUID(), second.organizationId(), first.email().toUpperCase(), null);
    }

    @Test
    void organizationHasOnlyOneHeadOffice() throws SQLException {
        Tenant tenant = createTenant();

        assertFails(UNIQUE_VIOLATION, INSERT_BRANCH, UUID.randomUUID(), tenant.organizationId(), "HO2", true);
    }

    @Test
    void usersCannotBeDeleted() throws SQLException {
        Tenant tenant = createTenant();

        assertFails(INSUFFICIENT_PRIVILEGE, "DELETE FROM app_user WHERE id = ?", tenant.userId());
    }

    @Test
    void auditLogIsAppendOnlyForTheRuntimeRole() throws SQLException {
        Tenant tenant = createTenant();
        update(INSERT_AUDIT, UUID.randomUUID(), tenant.organizationId(), "USER_CREATED", "SUCCESS");

        assertFails(INSUFFICIENT_PRIVILEGE, "UPDATE audit_log SET outcome = 'FAILED'");
        assertFails(INSUFFICIENT_PRIVILEGE, "DELETE FROM audit_log");
        assertFails(INSUFFICIENT_PRIVILEGE, "TRUNCATE audit_log");
    }

    @Test
    void auditLogTriggersStopTheOwnerToo() throws SQLException {
        try (Connection owner = DriverManager.getConnection(jdbcUrl("identity"), "identity_migrator", TEST_PASSWORD)) {
            owner.setAutoCommit(false);
            execute(owner, INSERT_AUDIT, UUID.randomUUID(), UUID.randomUUID(), "USER_CREATED", "SUCCESS");

            for (String sql : List.of("UPDATE audit_log SET outcome = 'FAILED'", "DELETE FROM audit_log",
                    "TRUNCATE audit_log")) {
                var savepoint = owner.setSavepoint();
                assertThatThrownBy(() -> execute(owner, sql))
                        .isInstanceOfSatisfying(SQLException.class,
                                e -> assertThat(e.getSQLState()).isEqualTo(APPEND_ONLY));
                owner.rollback(savepoint);
            }
            owner.rollback();
        }
    }

    @Test
    void onlyAnUnknownEmailSignInMayLackATenant() throws SQLException {
        update(INSERT_AUDIT, UUID.randomUUID(), null, "SIGN_IN_FAILED", "FAILED");

        assertThat(strings("SELECT id::text FROM audit_log WHERE organization_id IS NULL")).isEmpty();
        assertFails(CHECK_VIOLATION, INSERT_AUDIT, UUID.randomUUID(), null, "USER_CREATED", "SUCCESS");
    }

    @Test
    void emailLookupFindsTheTenantBeforeItIsKnown() throws SQLException {
        Tenant tenant = createTenant();
        useTenant(null);

        assertThat(strings("SELECT organization_id::text FROM find_user_by_email(?)", tenant.email().toUpperCase()))
                .containsExactly(tenant.organizationId().toString());
        assertThat(strings("SELECT organization_id::text FROM find_user_by_email(?)", newEmail())).isEmpty();
    }

    @Test
    void lookupFunctionsAreNotPublic() throws SQLException {
        assertThat(strings("""
                SELECT p.proname FROM pg_proc p, aclexplode(coalesce(p.proacl, acldefault('f', p.proowner))) a
                WHERE p.prosecdef AND a.grantee = 0""")).isEmpty();
    }

    @Test
    void organizationContactColumnsWorkUnderRls() throws SQLException {
        Tenant first = createTenant();
        Tenant second = createTenant();
        useTenant(first.organizationId());

        update("UPDATE organization SET contact_email = 'ops@example.com', contact_phone = '+91-9876543210' WHERE id = ?",
                first.organizationId());
        assertThat(strings("SELECT contact_email FROM organization WHERE id = ?", first.organizationId()))
                .containsExactly("ops@example.com");
        assertThat(strings("SELECT contact_phone FROM organization WHERE id = ?", first.organizationId()))
                .containsExactly("+91-9876543210");

        useTenant(second.organizationId());
        assertThat(strings("SELECT contact_email FROM organization WHERE id = ?", first.organizationId())).isEmpty();
    }

    /** Fails when a later migration adds a table and forgets row-level security. */
    @Test
    void everyTableHasRowLevelSecurity() throws SQLException {
        assertThat(strings("""
                SELECT relname FROM pg_class
                WHERE relnamespace = 'public'::regnamespace AND relkind IN ('r', 'p')
                  AND relname <> 'flyway_schema_history' AND NOT relrowsecurity""")).isEmpty();
    }

    private record Tenant(UUID organizationId, UUID branchId, UUID userId, String email) {
    }

    private Tenant createTenant() throws SQLException {
        Tenant tenant = new Tenant(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), newEmail());
        useTenant(tenant.organizationId());
        update(INSERT_ORGANIZATION, tenant.organizationId());
        update(INSERT_BRANCH, tenant.branchId(), tenant.organizationId(), "HO", true);
        update(INSERT_USER, tenant.userId(), tenant.organizationId(), tenant.email(), tenant.branchId());
        return tenant;
    }

    private static String newEmail() {
        return "user-" + UUID.randomUUID() + "@example.com";
    }

    private void useTenant(UUID organizationId) throws SQLException {
        strings("SELECT set_config('app.org_id', ?, true)", organizationId == null ? "" : organizationId.toString());
    }

    private void update(String sql, Object... parameters) throws SQLException {
        execute(app, sql, parameters);
    }

    /** A savepoint keeps the transaction usable after the expected failure. */
    private void assertFails(String sqlState, String sql, Object... parameters) throws SQLException {
        var savepoint = app.setSavepoint();
        assertThatThrownBy(() -> update(sql, parameters))
                .isInstanceOfSatisfying(SQLException.class, e -> assertThat(e.getSQLState()).isEqualTo(sqlState));
        app.rollback(savepoint);
    }

    private static void execute(Connection connection, String sql, Object... parameters) throws SQLException {
        try (PreparedStatement statement = prepare(connection, sql, parameters)) {
            statement.execute();
        }
    }

    private List<String> strings(String sql, Object... parameters) throws SQLException {
        try (PreparedStatement statement = prepare(app, sql, parameters);
                ResultSet result = statement.executeQuery()) {
            List<String> values = new ArrayList<>();
            while (result.next()) {
                values.add(result.getString(1));
            }
            return values;
        }
    }

    private static PreparedStatement prepare(Connection connection, String sql, Object... parameters)
            throws SQLException {
        PreparedStatement statement = connection.prepareStatement(sql);
        for (int i = 0; i < parameters.length; i++) {
            statement.setObject(i + 1, parameters[i]);
        }
        return statement;
    }
}
