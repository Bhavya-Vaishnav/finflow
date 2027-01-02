package com.finflow.identity.organization.service;

import java.util.Locale;

import com.finflow.identity.shared.exception.ApiException;
import com.finflow.identity.shared.exception.ErrorCode;
import com.finflow.identity.shared.validation.ValidationRules;

/** Validates organization business fields beyond bean annotations (FR-ORG-001, FR-ORG-003). */
public final class OrganizationValidator {

    private OrganizationValidator() {
    }

    public static String normalizeOptionalText(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    public static String normalizeRequiredCode(String value) {
        if (value == null || value.isBlank()) {
            throw new ApiException(ErrorCode.INVALID_STATE_CODE, "State code is required");
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        if (!ValidationRules.isValidStateCode(normalized)) {
            throw new ApiException(ErrorCode.INVALID_STATE_CODE,
                    "State code must be a valid 2-digit Indian GST state code");
        }
        return normalized;
    }

    public static String validatePan(String rawPan) {
        String pan = normalizeOptionalText(rawPan);
        if (pan == null) {
            return null;
        }
        String normalized = pan.toUpperCase(Locale.ROOT);
        if (!ValidationRules.isValidPan(normalized)) {
            throw new ApiException(ErrorCode.INVALID_PAN, "PAN must match format AAAAA9999A");
        }
        return normalized;
    }

    public static String validateOrganizationGstin(String rawGstin, String stateCode, String pan) {
        String gstin = normalizeOptionalText(rawGstin);
        if (gstin == null) {
            return null;
        }
        String normalized = gstin.toUpperCase(Locale.ROOT);
        if (!ValidationRules.isValidGstin(normalized)) {
            throw new ApiException(ErrorCode.INVALID_GSTIN,
                    "GSTIN must match the 15-character Indian GSTIN format");
        }
        if (stateCode != null && !normalized.substring(0, 2).equals(stateCode)) {
            throw new ApiException(ErrorCode.INVALID_GSTIN,
                    "GSTIN state prefix must match organization state code");
        }
        if (pan != null && !normalized.substring(2, 12).equals(pan)) {
            throw new ApiException(ErrorCode.INVALID_GSTIN,
                    "GSTIN PAN segment must match organization PAN");
        }
        return normalized;
    }
}
