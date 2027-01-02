package com.finflow.identity.shared.validation;

import java.time.ZoneId;
import java.util.Set;
import java.util.regex.Pattern;

/** Shared validation constants aligned with database constraints in V2. */
public final class ValidationRules {

    public static final int EMAIL_MAX_LENGTH = 254;
    public static final int LEGAL_NAME_MIN_LENGTH = 2;
    public static final int LEGAL_NAME_MAX_LENGTH = 150;
    public static final int FULL_NAME_MAX_LENGTH = 150;
    public static final int ADDRESS_MAX_LENGTH = 500;
    public static final int PHONE_MAX_LENGTH = 30;
    public static final int PASSWORD_MIN_LENGTH = 12;
    public static final int PASSWORD_MAX_UTF8_BYTES = 72;

    public static final String PAN_REGEX = "^[A-Z]{5}[0-9]{4}[A-Z]$";
    // Full 15-character Indian GSTIN structure: state code (01-38, 96, 97, 99) + PAN + entity code + 'Z' + check char.
    public static final String GSTIN_REGEX = "^(0[1-9]|[12][0-9]|3[0-8]|96|97|99)[A-Z]{5}[0-9]{4}[A-Z][1-9A-Z]Z[0-9A-Z]$";
    public static final String STATE_CODE_REGEX = "^(0[1-9]|[12][0-9]|3[0-8]|96|97|99)$";
    public static final String BRANCH_CODE_REGEX = "^[A-Z0-9]{2,10}$";

    public static final Pattern PAN_PATTERN = Pattern.compile(PAN_REGEX);
    public static final Pattern GSTIN_PATTERN = Pattern.compile(GSTIN_REGEX);
    public static final Pattern STATE_CODE_PATTERN = Pattern.compile(STATE_CODE_REGEX);
    public static final Pattern BRANCH_CODE_PATTERN = Pattern.compile(BRANCH_CODE_REGEX);

    public static final String DEFAULT_LOCALE = "en-IN";
    public static final String DEFAULT_TIME_ZONE = "Asia/Kolkata";
    public static final String BASE_CURRENCY = "INR";
    public static final short DEFAULT_FISCAL_YEAR_START_MONTH = 4;

    private static final Set<String> SUPPORTED_TIME_ZONES = ZoneId.getAvailableZoneIds();

    private ValidationRules() {
    }

    public static boolean isValidPan(String pan) {
        return pan != null && PAN_PATTERN.matcher(pan).matches();
    }

    public static boolean isValidGstin(String gstin) {
        return gstin != null && GSTIN_PATTERN.matcher(gstin).matches();
    }

    public static boolean isValidStateCode(String stateCode) {
        return stateCode != null && STATE_CODE_PATTERN.matcher(stateCode).matches();
    }

    public static boolean isValidTimeZone(String zoneId) {
        return zoneId != null && !zoneId.isBlank() && SUPPORTED_TIME_ZONES.contains(zoneId);
    }
}
