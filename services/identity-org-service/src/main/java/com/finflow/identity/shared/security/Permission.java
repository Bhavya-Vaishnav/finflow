package com.finflow.identity.shared.security;

/** Permissions owned by Identity & Organization Service (SRS Section 3.1 matrix). */
public enum Permission {
    ORG_READ,
    ORG_WRITE,
    USER_READ,
    USER_WRITE,
    EMPLOYEE_READ,
    EMPLOYEE_WRITE,
    AUDIT_READ
}
