package com.finflow.identity.shared.tenant;

import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Executes database work inside a transaction with transaction-local PostgreSQL RLS tenant context.
 * Uses set_config('app.org_id', ?, true) so pooled connections never retain tenant state (FR-ORG-007).
 */
@Component
public class TenantTransactionExecutor {

    private static final String SET_TENANT_SQL = "SELECT set_config('app.org_id', :orgId, true)";
    private static final ThreadLocal<UUID> ACTIVE_TENANT = new ThreadLocal<>();

    private final JdbcClient jdbcClient;
    private final TransactionTemplate requiredTx;
    private final TransactionTemplate readOnlyTx;
    private final TransactionTemplate requiresNewTx;
    private final TransactionTemplate noTenantTx;

    public TenantTransactionExecutor(PlatformTransactionManager transactionManager, JdbcClient jdbcClient) {
        this.jdbcClient = Objects.requireNonNull(jdbcClient, "jdbcClient must not be null");
        this.requiredTx = new TransactionTemplate(transactionManager);
        this.requiredTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRED);

        this.readOnlyTx = new TransactionTemplate(transactionManager);
        this.readOnlyTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRED);
        this.readOnlyTx.setReadOnly(true);

        this.requiresNewTx = new TransactionTemplate(transactionManager);
        this.requiresNewTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        this.noTenantTx = new TransactionTemplate(transactionManager);
        this.noTenantTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public <T> T inTenant(UUID organizationId, Supplier<T> action) {
        Objects.requireNonNull(organizationId, "organizationId must not be null");
        Objects.requireNonNull(action, "action must not be null");
        return executeWithTenant(requiredTx, organizationId, false, action);
    }

    public void inTenantVoid(UUID organizationId, Runnable action) {
        Objects.requireNonNull(action, "action must not be null");
        inTenant(organizationId, () -> {
            action.run();
            return null;
        });
    }

    public <T> T inReadOnlyTenant(UUID organizationId, Supplier<T> action) {
        Objects.requireNonNull(organizationId, "organizationId must not be null");
        Objects.requireNonNull(action, "action must not be null");
        return executeWithTenant(readOnlyTx, organizationId, false, action);
    }

    /** Starts an independent transaction scoped to the tenant (e.g., failed login or DENIED audit). */
    public <T> T inNewTenant(UUID organizationId, Supplier<T> action) {
        Objects.requireNonNull(organizationId, "organizationId must not be null");
        Objects.requireNonNull(action, "action must not be null");
        return executeWithTenant(requiresNewTx, organizationId, true, action);
    }

    public void inNewTenantVoid(UUID organizationId, Runnable action) {
        Objects.requireNonNull(action, "action must not be null");
        inNewTenant(organizationId, () -> {
            action.run();
            return null;
        });
    }

    /**
     * Runs without a tenant strictly for ADR 0014 SECURITY DEFINER pre-login lookups
     * and ADR 0013 unknown-email SIGN_IN_FAILED audit inserts.
     */
    public <T> T withoutTenant(Supplier<T> action) {
        Objects.requireNonNull(action, "action must not be null");
        UUID previous = ACTIVE_TENANT.get();
        ACTIVE_TENANT.remove();
        try {
            return noTenantTx.execute(status -> {
                clearTenantSetting();
                return action.get();
            });
        } finally {
            restoreTenant(previous);
        }
    }

    public UUID currentTenant() {
        return ACTIVE_TENANT.get();
    }

    private <T> T executeWithTenant(
            TransactionTemplate template,
            UUID organizationId,
            boolean forceNew,
            Supplier<T> action) {
        UUID previous = ACTIVE_TENANT.get();
        if (!forceNew && TransactionSynchronizationManager.isActualTransactionActive()
                && previous != null && !previous.equals(organizationId)) {
            throw new IllegalStateException(
                    "Cannot switch tenant context inside an active transaction");
        }
        ACTIVE_TENANT.set(organizationId);
        try {
            return template.execute(status -> {
                applyTenantSetting(organizationId);
                return action.get();
            });
        } finally {
            restoreTenant(previous);
        }
    }

    private void applyTenantSetting(UUID organizationId) {
        jdbcClient.sql(SET_TENANT_SQL)
                .param("orgId", organizationId.toString())
                .query(String.class)
                .single();
    }

    private void clearTenantSetting() {
        jdbcClient.sql(SET_TENANT_SQL)
                .param("orgId", "")
                .query(String.class)
                .single();
    }

    private static void restoreTenant(UUID previous) {
        if (previous == null) {
            ACTIVE_TENANT.remove();
        } else {
            ACTIVE_TENANT.set(previous);
        }
    }
}
