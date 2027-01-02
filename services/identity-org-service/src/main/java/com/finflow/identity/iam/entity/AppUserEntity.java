package com.finflow.identity.iam.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** User account entity mapped to app_user (V2__organization_and_users.sql). */
@Entity
@Table(name = "app_user")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AppUserEntity {

    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "email", nullable = false, length = 254)
    private String email;

    @Column(name = "full_name", nullable = false, length = 150)
    private String fullName;

    @Column(name = "password_hash", length = 100)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 12)
    private UserStatus status;

    @Column(name = "failed_sign_ins", nullable = false)
    private int failedSignIns;

    @Column(name = "first_failed_at")
    private Instant firstFailedAt;

    @Column(name = "locked_until")
    private Instant lockedUntil;

    @Column(name = "branch_id")
    private UUID branchId;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "created_by")
    private UUID createdBy;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public static AppUserEntity createUnverifiedOwner(
            UUID id,
            UUID organizationId,
            String email,
            String fullName,
            String passwordHash,
            UUID branchId,
            Instant now) {
        AppUserEntity user = new AppUserEntity();
        user.id = id;
        user.organizationId = organizationId;
        user.email = email;
        user.fullName = fullName;
        user.passwordHash = passwordHash;
        user.status = UserStatus.UNVERIFIED;
        user.failedSignIns = 0;
        user.branchId = branchId;
        user.version = 0L;
        user.createdAt = now;
        user.createdBy = id;
        user.updatedAt = now;
        return user;
    }

    public void activate(Instant now) {
        this.status = UserStatus.ACTIVE;
        this.updatedAt = now;
    }
}
