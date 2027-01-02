package com.finflow.identity.organization.entity;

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

/** Branch entity mapped to branch (V2__organization_and_users.sql). */
@Entity
@Table(name = "branch")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class BranchEntity {

    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "code", nullable = false, length = 10)
    private String code;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Column(name = "address", nullable = false, length = 500)
    private String address;

    @Column(name = "gstin", length = 15)
    private String gstin;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 8)
    private BranchStatus status;

    @Column(name = "head_office", nullable = false)
    private boolean headOffice;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "created_by")
    private UUID createdBy;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public static BranchEntity createHeadOffice(
            UUID id,
            UUID organizationId,
            String code,
            String name,
            String address,
            String gstin,
            UUID createdBy,
            Instant now) {
        BranchEntity entity = new BranchEntity();
        entity.id = id;
        entity.organizationId = organizationId;
        entity.code = code;
        entity.name = name;
        entity.address = address;
        entity.gstin = gstin;
        entity.status = BranchStatus.ACTIVE;
        entity.headOffice = true;
        entity.version = 0L;
        entity.createdAt = now;
        entity.createdBy = createdBy;
        entity.updatedAt = now;
        return entity;
    }
}
