package com.finflow.identity.iam.entity;

import java.time.Instant;
import java.util.Arrays;
import java.util.Objects;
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

/** Hashed single-use token entity mapped to one_time_token (V2__organization_and_users.sql). */
@Entity
@Table(name = "one_time_token")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OneTimeTokenEntity {

    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "purpose", nullable = false, length = 20)
    private OneTimeTokenPurpose purpose;

    @Column(name = "token_hash", nullable = false, unique = true)
    private byte[] tokenHash;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "used_at")
    private Instant usedAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "created_by")
    private UUID createdBy;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public static OneTimeTokenEntity create(
            UUID id,
            UUID organizationId,
            UUID userId,
            OneTimeTokenPurpose purpose,
            byte[] tokenHash,
            Instant expiresAt,
            UUID createdBy,
            Instant now) {
        Objects.requireNonNull(tokenHash, "tokenHash must not be null");
        if (tokenHash.length != 32) {
            throw new IllegalArgumentException("tokenHash must be exactly 32 bytes (SHA-256)");
        }
        OneTimeTokenEntity entity = new OneTimeTokenEntity();
        entity.id = id;
        entity.organizationId = organizationId;
        entity.userId = userId;
        entity.purpose = purpose;
        entity.tokenHash = Arrays.copyOf(tokenHash, tokenHash.length);
        entity.expiresAt = expiresAt;
        entity.usedAt = null;
        entity.version = 0L;
        entity.createdAt = now;
        entity.createdBy = createdBy;
        entity.updatedAt = now;
        return entity;
    }

    public boolean isUsableAt(Instant now) {
        return usedAt == null && expiresAt.isAfter(now);
    }

    public void markUsed(Instant now) {
        this.usedAt = now;
        this.updatedAt = now;
    }
}
