package com.finflow.identity.iam.dto;

import com.finflow.identity.shared.validation.ValidationRules;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterOrganizationRequest(
        @NotBlank @Size(min = ValidationRules.LEGAL_NAME_MIN_LENGTH, max = ValidationRules.LEGAL_NAME_MAX_LENGTH)
        String legalName,
        @Size(max = ValidationRules.LEGAL_NAME_MAX_LENGTH)
        String tradeName,
        @Size(max = 10)
        String pan,
        @Size(max = 15)
        String gstin,
        @NotBlank @Size(max = ValidationRules.ADDRESS_MAX_LENGTH)
        String address,
        @NotBlank @Size(min = 2, max = 2)
        String stateCode,
        @Email @Size(max = ValidationRules.EMAIL_MAX_LENGTH)
        String contactEmail,
        @Size(max = ValidationRules.PHONE_MAX_LENGTH)
        String contactPhone,
        @NotBlank @Size(max = ValidationRules.FULL_NAME_MAX_LENGTH)
        String ownerFullName,
        @NotBlank @Email @Size(max = ValidationRules.EMAIL_MAX_LENGTH)
        String ownerEmail,
        @NotBlank
        String password) {
}
