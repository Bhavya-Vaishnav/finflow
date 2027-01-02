package com.finflow.identity.organization.dto;

import java.util.UUID;

public record RegisterOrganizationData(
        UUID organizationId,
        UUID ownerUserId,
        String legalName,
        String tradeName,
        String pan,
        String gstin,
        String address,
        String stateCode,
        String contactEmail,
        String contactPhone,
        String correlationId,
        String clientIp,
        String userAgent) {
}
