package com.finflow.identity.audit.dto;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Command DTO for recording an audit entry from other modules without exposing AuditLogEntity. */
public record AuditRecordCommand(
        UUID organizationId,
        UUID actorUserId,
        List<String> actorRoles,
        String actorComponent,
        String clientIp,
        String userAgent,
        String action,
        String entityType,
        UUID entityId,
        String outcome,
        Map<String, Object> beforeValues,
        Map<String, Object> afterValues,
        String correlationId,
        String reason) {
}
