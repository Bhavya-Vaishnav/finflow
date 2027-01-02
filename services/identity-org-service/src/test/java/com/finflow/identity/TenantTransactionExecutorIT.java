package com.finflow.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.UUID;

import com.finflow.identity.shared.tenant.TenantTransactionExecutor;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;

/** Verifies transaction-local RLS tenant scoping and HikariCP connection safety (FR-ORG-007). */
class TenantTransactionExecutorIT extends AbstractPostgresIT {

    @Autowired
    private TenantTransactionExecutor tenantTx;

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Test
    void isolatesRowsPerTenantAndClearsContextAfterCommit() {
        UUID firstOrg = UUID.randomUUID();
        UUID secondOrg = UUID.randomUUID();

        tenantTx.inTenantVoid(firstOrg, () -> insertOrganization(firstOrg, "First Org"));
        tenantTx.inTenantVoid(secondOrg, () -> insertOrganization(secondOrg, "Second Org"));

        List<UUID> visibleToFirst = tenantTx.inReadOnlyTenant(firstOrg, () ->
                jdbcClient.sql("SELECT id FROM organization").query(UUID.class).list());
        assertThat(visibleToFirst).containsExactly(firstOrg);

        List<UUID> visibleToSecond = tenantTx.inReadOnlyTenant(secondOrg, () ->
                jdbcClient.sql("SELECT id FROM organization").query(UUID.class).list());
        assertThat(visibleToSecond).containsExactly(secondOrg);

        String leakedTenant = jdbcClient.sql("SELECT current_org()::text").query(String.class).optional().orElse(null);
        assertThat(leakedTenant).isNull();
    }

    @Test
    void rejectsSwitchingTenantInsideActiveTransaction() {
        UUID firstOrg = UUID.randomUUID();
        UUID secondOrg = UUID.randomUUID();

        assertThatThrownBy(() -> tenantTx.inTenantVoid(firstOrg, () ->
                tenantTx.inTenantVoid(secondOrg, () -> {
                })))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("switch tenant");
    }

    @Test
    void readOnlyTenantBlocksWrites() {
        UUID orgId = UUID.randomUUID();
        assertThatThrownBy(() -> tenantTx.inReadOnlyTenant(orgId, () -> {
            insertOrganization(orgId, "Should Fail");
            return null;
        })).isInstanceOf(DataAccessException.class);
    }

    @Test
    void newTenantTransactionCommitsIndependentlyOfOuterRollback() {
        UUID outerOrg = UUID.randomUUID();
        UUID innerOrg = UUID.randomUUID();

        assertThatThrownBy(() -> transactionTemplate.execute(status -> {
            tenantTx.inTenantVoid(outerOrg, () -> insertOrganization(outerOrg, "Outer Org"));
            tenantTx.inNewTenantVoid(innerOrg, () -> insertOrganization(innerOrg, "Inner Org"));
            throw new RuntimeException("force outer rollback");
        })).isInstanceOf(RuntimeException.class);

        List<UUID> outerVisible = tenantTx.inReadOnlyTenant(outerOrg, () ->
                jdbcClient.sql("SELECT id FROM organization").query(UUID.class).list());
        List<UUID> innerVisible = tenantTx.inReadOnlyTenant(innerOrg, () ->
                jdbcClient.sql("SELECT id FROM organization").query(UUID.class).list());

        assertThat(outerVisible).isEmpty();
        assertThat(innerVisible).containsExactly(innerOrg);
    }

    @Test
    void withoutTenantLeavesCurrentOrgNullAndSupportsPreLoginLookup() {
        UUID orgId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        String email = "lookup-" + UUID.randomUUID() + "@example.com";

        tenantTx.inTenantVoid(orgId, () -> {
            insertOrganization(orgId, "Lookup Org");
            jdbcClient.sql("""
                    INSERT INTO branch (id, organization_id, code, name, address, head_office)
                    VALUES (:id, :orgId, 'HO', 'Head Office', 'Ahmedabad', true)
                    """)
                    .param("id", branchId)
                    .param("orgId", orgId)
                    .update();
            jdbcClient.sql("""
                    INSERT INTO app_user (id, organization_id, email, full_name, status, branch_id)
                    VALUES (:id, :orgId, :email, 'Lookup User', 'INVITED', :branchId)
                    """)
                    .param("id", userId)
                    .param("orgId", orgId)
                    .param("email", email)
                    .param("branchId", branchId)
                    .update();
        });

        UUID foundOrg = tenantTx.withoutTenant(() -> {
            String current = jdbcClient.sql("SELECT current_org()::text").query(String.class).optional().orElse(null);
            assertThat(current).isNull();
            return jdbcClient.sql("SELECT organization_id FROM find_user_by_email(:email)")
                    .param("email", email.toUpperCase())
                    .query(UUID.class)
                    .single();
        });
        assertThat(foundOrg).isEqualTo(orgId);
    }

    private void insertOrganization(UUID orgId, String legalName) {
        jdbcClient.sql("""
                INSERT INTO organization (id, legal_name, address, state_code)
                VALUES (:id, :name, 'Ahmedabad', '24')
                """)
                .param("id", orgId)
                .param("name", legalName)
                .update();
    }
}
