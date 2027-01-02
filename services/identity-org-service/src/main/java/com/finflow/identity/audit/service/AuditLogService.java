package com.finflow.identity.audit.service;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Clock;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import com.finflow.identity.audit.dto.AuditRecordCommand;
import com.finflow.identity.audit.entity.AuditLogEntity;
import com.finflow.identity.audit.entity.AuditOutcome;
import com.finflow.identity.audit.repository.AuditLogRepository;
import com.finflow.identity.shared.config.FinFlowProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

/** Writes append-only audit rows inside the caller's transaction (FR-AUDIT-003). */
@Service
@RequiredArgsConstructor
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final FinFlowProperties properties;

    public UUID record(AuditRecordCommand command) {
        Objects.requireNonNull(command, "command must not be null");
        UUID auditId = UUID.randomUUID();
        AuditLogEntity entity = AuditLogEntity.create(
                auditId,
                clock.instant(),
                command.organizationId(),
                command.actorUserId(),
                command.actorRoles(),
                command.actorComponent(),
                parseIp(command.clientIp()),
                command.userAgent(),
                command.action(),
                command.entityType(),
                command.entityId(),
                AuditOutcome.valueOf(command.outcome()),
                toJsonOrNull(command.beforeValues()),
                toJsonOrNull(command.afterValues()),
                command.correlationId(),
                command.reason(),
                properties.serviceName());
        auditLogRepository.save(entity);
        return auditId;
    }

    private String toJsonOrNull(Map<String, Object> values) {
        return values == null ? null : objectMapper.writeValueAsString(values);
    }

    private static InetAddress parseIp(String rawIp) {
        if (rawIp == null || rawIp.isBlank()) {
            return null;
        }
        String trimmed = rawIp.trim();
        try {
            return InetAddress.getByName(trimmed);
        } catch (UnknownHostException ex) {
            return null;
        }
    }
}
