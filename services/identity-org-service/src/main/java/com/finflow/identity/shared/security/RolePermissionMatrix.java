package com.finflow.identity.shared.security;

import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Single source of truth for the Identity & Organization permission matrix (SRS Section 3.1).
 * Access is denied by default; permissions are the union across a user's assigned roles.
 */
public final class RolePermissionMatrix {

    private static final Map<Role, Set<Permission>> MATRIX;

    static {
        EnumMap<Role, Set<Permission>> map = new EnumMap<>(Role.class);
        map.put(Role.ORG_OWNER, Collections.unmodifiableSet(EnumSet.of(
                Permission.ORG_READ,
                Permission.ORG_WRITE,
                Permission.USER_READ,
                Permission.USER_WRITE,
                Permission.EMPLOYEE_READ,
                Permission.EMPLOYEE_WRITE,
                Permission.AUDIT_READ)));
        map.put(Role.ORG_ADMIN, Collections.unmodifiableSet(EnumSet.of(
                Permission.ORG_READ,
                Permission.ORG_WRITE,
                Permission.USER_READ,
                Permission.USER_WRITE,
                Permission.EMPLOYEE_READ,
                Permission.EMPLOYEE_WRITE)));
        map.put(Role.ACCOUNTANT, Collections.unmodifiableSet(EnumSet.of(
                Permission.ORG_READ)));
        map.put(Role.BILLING_CLERK, Collections.unmodifiableSet(EnumSet.of(
                Permission.ORG_READ)));
        map.put(Role.AUDITOR, Collections.unmodifiableSet(EnumSet.of(
                Permission.ORG_READ,
                Permission.USER_READ,
                Permission.EMPLOYEE_READ,
                Permission.AUDIT_READ)));
        MATRIX = Collections.unmodifiableMap(map);
    }

    private RolePermissionMatrix() {
    }

    public static Set<Permission> permissionsFor(Role role) {
        if (role == null) {
            return Set.of();
        }
        return MATRIX.getOrDefault(role, Set.of());
    }

    public static Set<Permission> permissionsFor(Collection<Role> roles) {
        if (roles == null || roles.isEmpty()) {
            return Set.of();
        }
        EnumSet<Permission> union = EnumSet.noneOf(Permission.class);
        for (Role role : roles) {
            union.addAll(permissionsFor(role));
        }
        return Collections.unmodifiableSet(union);
    }

    public static boolean hasPermission(Collection<Role> roles, Permission permission) {
        if (permission == null || roles == null || roles.isEmpty()) {
            return false;
        }
        for (Role role : roles) {
            if (permissionsFor(role).contains(permission)) {
                return true;
            }
        }
        return false;
    }
}
