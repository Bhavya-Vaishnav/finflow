package com.finflow.identity.organization.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Organization tenant entity mapped to organization (V2 + V5). */
@Entity
@Table(name = "organization")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OrganizationEntity {

    @Id
    private UUID id;

    @Column(name = "legal_name", nullable = false, length = 150)
    private String legalName;

    @Column(name = "trade_name", length = 150)
    private String tradeName;

    @Column(name = "pan", length = 10)
    private String pan;

    @Column(name = "gstin", length = 15)
    private String gstin;

    @Column(name = "address", nullable = false, length = 500)
    private String address;

    @Column(name = "state_code", nullable = false, length = 2)
    private String stateCode;

    @Column(name = "contact_email", length = 254)
    private String contactEmail;

    @Column(name = "contact_phone", length = 30)
    private String contactPhone;

    @Column(name = "fiscal_year_start_month", nullable = false)
    private short fiscalYearStartMonth;

    @Column(name = "base_currency", nullable = false, length = 3)
    private String baseCurrency;

    @Column(name = "time_zone", nullable = false, length = 50)
    private String timeZone;

    @Column(name = "locale", nullable = false, length = 10)
    private String locale;

    @Column(name = "default_branch_id")
    private UUID defaultBranchId;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "created_by")
    private UUID createdBy;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public static OrganizationEntity create(
            UUID id,
            String legalName,
            String tradeName,
            String pan,
            String gstin,
            String address,
            String stateCode,
            String contactEmail,
            String contactPhone,
            short fiscalYearStartMonth,
            String baseCurrency,
            String timeZone,
            String locale,
            UUID createdBy,
            Instant now) {
        OrganizationEntity entity = new OrganizationEntity();
        entity.id = id;
        entity.legalName = legalName;
        entity.tradeName = tradeName;
        entity.pan = pan;
        entity.gstin = gstin;
        entity.address = address;
        entity.stateCode = stateCode;
        entity.contactEmail = contactEmail;
        entity.contactPhone = contactPhone;
        entity.fiscalYearStartMonth = fiscalYearStartMonth;
        entity.baseCurrency = baseCurrency;
        entity.timeZone = timeZone;
        entity.locale = locale;
        entity.defaultBranchId = null;
        entity.version = 0L;
        entity.createdAt = now;
        entity.createdBy = createdBy;
        entity.updatedAt = now;
        return entity;
    }
}
