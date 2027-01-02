package com.finflow.identity.iam.entity;

import java.time.Instant;
import java.util.UUID;

import com.finflow.identity.shared.security.Role;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** User-to-role assignment entity mapped to user_role (V2__organization_and_users.sql). */
@Entity
@Table(name = "user_role")
@IdClass(UserRoleId.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserRoleEntity {

    @Id
    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Id
    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 20)
    private Role role;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "created_by")
    private UUID createdBy;

    public static UserRoleEntity assign(UUID organizationId, UUID userId, Role role, UUID createdBy, Instant now) {
        UserRoleEntity entity = new UserRoleEntity();
        entity.organizationId = organizationId;
        entity.userId = userId;
        entity.role = role;
        entity.createdBy = createdBy;
        entity.createdAt = now;
        return entity;
    }
}
