package com.finflow.identity.iam.dto;

import java.time.Instant;
import java.util.UUID;

public record RegisterOrganizationResponse(
        UUID organizationId,
        String legalName,
        String tradeName,
        String stateCode,
        short fiscalYearStartMonth,
        String baseCurrency,
        String timeZone,
        String locale,
        UUID headOfficeBranchId,
        String headOfficeCode,
        UUID ownerUserId,
        String ownerStatus,
        Instant verificationExpiresAt) {

    public static RegisterOrganizationResponse from(RegisterOrganizationResult result) {
        return new RegisterOrganizationResponse(
                result.organizationId(),
                result.legalName(),
                result.tradeName(),
                result.stateCode(),
                result.fiscalYearStartMonth(),
                result.baseCurrency(),
                result.timeZone(),
                result.locale(),
                result.headOfficeBranchId(),
                result.headOfficeCode(),
                result.ownerUserId(),
                result.ownerStatus(),
                result.verificationExpiresAt());
    }
}
