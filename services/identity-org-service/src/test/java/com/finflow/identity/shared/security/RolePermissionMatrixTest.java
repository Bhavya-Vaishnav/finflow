package com.finflow.identity.shared.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

class RolePermissionMatrixTest {

    @Test
    void orgOwnerHasAllIdentityPermissions() {
        assertThat(RolePermissionMatrix.permissionsFor(Role.ORG_OWNER))
                .containsExactlyInAnyOrder(Permission.values());
    }

    @Test
    void orgAdminCannotReadAuditLogs() {
        assertThat(RolePermissionMatrix.permissionsFor(Role.ORG_ADMIN))
                .containsExactlyInAnyOrder(
                        Permission.ORG_READ,
                        Permission.ORG_WRITE,
                        Permission.USER_READ,
                        Permission.USER_WRITE,
                        Permission.EMPLOYEE_READ,
                        Permission.EMPLOYEE_WRITE)
                .doesNotContain(Permission.AUDIT_READ);
    }

    @Test
    void accountantAndBillingClerkOnlyReadOrganization() {
        assertThat(RolePermissionMatrix.permissionsFor(Role.ACCOUNTANT))
                .containsExactly(Permission.ORG_READ);
        assertThat(RolePermissionMatrix.permissionsFor(Role.BILLING_CLERK))
                .containsExactly(Permission.ORG_READ);
    }

    @Test
    void auditorIsReadOnlyAcrossOrganizationUsersEmployeesAndAudit() {
        assertThat(RolePermissionMatrix.permissionsFor(Role.AUDITOR))
                .containsExactlyInAnyOrder(
                        Permission.ORG_READ,
                        Permission.USER_READ,
                        Permission.EMPLOYEE_READ,
                        Permission.AUDIT_READ);
    }

    @Test
    void multipleRolesCombinePermissionsAndEmptyDeniesByDefault() {
        assertThat(RolePermissionMatrix.hasPermission(List.of(Role.ACCOUNTANT, Role.AUDITOR), Permission.AUDIT_READ))
                .isTrue();
        assertThat(RolePermissionMatrix.hasPermission(List.of(Role.ACCOUNTANT, Role.AUDITOR), Permission.USER_WRITE))
                .isFalse();
        assertThat(RolePermissionMatrix.hasPermission(Set.of(), Permission.ORG_READ)).isFalse();
        assertThat(RolePermissionMatrix.hasPermission(null, Permission.ORG_READ)).isFalse();
        assertThat(RolePermissionMatrix.permissionsFor((Role) null)).isEmpty();
    }
}
