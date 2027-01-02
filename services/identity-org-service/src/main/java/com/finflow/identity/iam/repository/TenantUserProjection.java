package com.finflow.identity.iam.repository;

import java.util.UUID;

/** Minimal identifier projection returned by ADR 0014 SECURITY DEFINER lookup functions. */
public interface TenantUserProjection {

    UUID getOrganizationId();

    UUID getUserId();
}
