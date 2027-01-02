package com.finflow.identity.organization.dto;

import java.util.UUID;

public record RegisteredOrganizationView(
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
        long version) {
}
