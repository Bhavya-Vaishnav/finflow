package com.finflow.identity.iam.dto;

import java.time.Instant;
import java.util.UUID;

public record RegisterOrganizationResult(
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
        Instant verificationExpiresAt,
        long version) {
}
