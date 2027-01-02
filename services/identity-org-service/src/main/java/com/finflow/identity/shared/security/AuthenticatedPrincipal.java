package com.finflow.identity.shared.security;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Authenticated caller derived solely from a validated access token (no personal data). */
public record AuthenticatedPrincipal(
        UUID userId,
        UUID organizationId,
        Set<Role> roles,
        String tokenId) {

    public AuthenticatedPrincipal {
        Objects.requireNonNull(userId, "userId must not be null");
        Objects.requireNonNull(organizationId, "organizationId must not be null");
        Objects.requireNonNull(tokenId, "tokenId must not be null");
        if (roles == null || roles.isEmpty()) {
            roles = Set.of();
        } else {
            roles = Collections.unmodifiableSet(EnumSet.copyOf(roles));
        }
    }

    public Set<Permission> permissions() {
        return RolePermissionMatrix.permissionsFor(roles);
    }

    public boolean hasRole(Role role) {
        return role != null && roles.contains(role);
    }

    public boolean hasPermission(Permission permission) {
        return RolePermissionMatrix.hasPermission(roles, permission);
    }
}
