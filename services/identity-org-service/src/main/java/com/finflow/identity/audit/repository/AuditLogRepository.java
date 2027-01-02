package com.finflow.identity.audit.repository;

import java.util.UUID;

import com.finflow.identity.audit.entity.AuditLogEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditLogRepository extends JpaRepository<AuditLogEntity, UUID> {
}
