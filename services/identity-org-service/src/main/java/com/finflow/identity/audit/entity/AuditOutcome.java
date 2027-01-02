package com.finflow.identity.audit.entity;

/** Allowed audit outcomes matching the CHECK constraint in V3__audit_and_outbox.sql. */
public enum AuditOutcome {
    SUCCESS,
    DENIED,
    FAILED
}
