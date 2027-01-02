package com.finflow.identity.iam.dto;

public record RegisterOrganizationCommand(
        String legalName,
        String tradeName,
        String pan,
        String gstin,
        String address,
        String stateCode,
        String contactEmail,
        String contactPhone,
        String ownerFullName,
        String ownerEmail,
        String password,
        String correlationId,
        String clientIp,
        String userAgent) {
}
