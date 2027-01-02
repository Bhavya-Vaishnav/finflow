package com.finflow.identity.audit.entity;

import java.net.InetAddress;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Immutable append-only audit log entity enforcing ADR 0013 tenant rules (FR-AUDIT-002). */
@Entity
@Table(name = "audit_log")
@Immutable
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AuditLogEntity {

    @Id
    private UUID id;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    @Column(name = "organization_id")
    private UUID organizationId;

    @Column(name = "actor_user_id")
    private UUID actorUserId;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "actor_roles", columnDefinition = "text[]")
    private String[] actorRoles;

    @Column(name = "actor_component", length = 50)
    private String actorComponent;

    @JdbcTypeCode(SqlTypes.INET)
    @Column(name = "client_ip", columnDefinition = "inet")
    private InetAddress clientIp;

    @Column(name = "user_agent", length = 500)
    private String userAgent;

    @Column(name = "action", nullable = false, length = 60)
    private String action;

    @Column(name = "entity_type", length = 40)
    private String entityType;

    @Column(name = "entity_id")
    private UUID entityId;

    @Enumerated(EnumType.STRING)
    @Column(name = "outcome", nullable = false, length = 7)
    private AuditOutcome outcome;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "before_values", columnDefinition = "jsonb")
    private String beforeValues;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "after_values", columnDefinition = "jsonb")
    private String afterValues;

    @Column(name = "correlation_id", nullable = false, length = 64)
    private String correlationId;

    @Column(name = "reason", length = 500)
    private String reason;

    @Column(name = "service_name", nullable = false, length = 50)
    private String serviceName;

    public static AuditLogEntity create(
            UUID id,
            Instant occurredAt,
            UUID organizationId,
            UUID actorUserId,
            List<String> actorRoles,
            String actorComponent,
            InetAddress clientIp,
            String userAgent,
            String action,
            String entityType,
            UUID entityId,
            AuditOutcome outcome,
            String beforeValuesJson,
            String afterValuesJson,
            String correlationId,
            String reason,
            String serviceName) {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
        Objects.requireNonNull(action, "action must not be null");
        Objects.requireNonNull(outcome, "outcome must not be null");
        Objects.requireNonNull(correlationId, "correlationId must not be null");
        Objects.requireNonNull(serviceName, "serviceName must not be null");
        if (organizationId == null
                && !("SIGN_IN_FAILED".equals(action) && outcome == AuditOutcome.FAILED && actorUserId == null)) {
            throw new IllegalArgumentException(
                    "organizationId may be null only for unknown-email SIGN_IN_FAILED audit entries");
        }
        AuditLogEntity entity = new AuditLogEntity();
        entity.id = id;
        entity.occurredAt = occurredAt;
        entity.organizationId = organizationId;
        entity.actorUserId = actorUserId;
        entity.actorRoles = (actorRoles == null || actorRoles.isEmpty()) ? null : actorRoles.toArray(String[]::new);
        entity.actorComponent = actorComponent;
        entity.clientIp = clientIp;
        entity.userAgent = userAgent;
        entity.action = action;
        entity.entityType = entityType;
        entity.entityId = entityId;
        entity.outcome = outcome;
        entity.beforeValues = beforeValuesJson;
        entity.afterValues = afterValuesJson;
        entity.correlationId = correlationId;
        entity.reason = reason;
        entity.serviceName = serviceName;
        return entity;
    }
}
