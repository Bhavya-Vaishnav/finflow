package com.finflow.identity.iam.service;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Objects;

import com.finflow.identity.shared.exception.ApiException;
import com.finflow.identity.shared.exception.ErrorCode;
import com.finflow.identity.shared.validation.ValidationRules;

/**
 * Password rules per FR-IDENTITY-003 and approved amendment D3 / ADR 0012:
 * 12 characters minimum, 72 UTF-8 bytes maximum, no composition rules,
 * must not contain the email local part, and must not match the common-password list.
 */
public final class PasswordPolicy {

    private final CommonPasswordChecker commonPasswordChecker;

    public PasswordPolicy(CommonPasswordChecker commonPasswordChecker) {
        this.commonPasswordChecker = Objects.requireNonNull(commonPasswordChecker);
    }

    public void validate(String password, String email) {
        if (password == null || password.isEmpty()) {
            throw new ApiException(ErrorCode.WEAK_PASSWORD, "Password is required");
        }
        int charCount = password.codePointCount(0, password.length());
        if (charCount < ValidationRules.PASSWORD_MIN_LENGTH) {
            throw new ApiException(ErrorCode.WEAK_PASSWORD,
                    "Password must be at least " + ValidationRules.PASSWORD_MIN_LENGTH + " characters long");
        }
        int utf8Bytes = password.getBytes(StandardCharsets.UTF_8).length;
        if (utf8Bytes > ValidationRules.PASSWORD_MAX_UTF8_BYTES) {
            throw new ApiException(ErrorCode.WEAK_PASSWORD,
                    "Password must not exceed " + ValidationRules.PASSWORD_MAX_UTF8_BYTES + " UTF-8 bytes");
        }
        if (containsEmailLocalPart(password, email)) {
            throw new ApiException(ErrorCode.WEAK_PASSWORD,
                    "Password must not contain the email local part");
        }
        if (commonPasswordChecker.isCommon(password)) {
            throw new ApiException(ErrorCode.WEAK_PASSWORD,
                    "Password is too common; choose a less predictable passphrase");
        }
    }

    private static boolean containsEmailLocalPart(String password, String email) {
        if (email == null || email.isBlank()) {
            return false;
        }
        int atIndex = email.indexOf('@');
        if (atIndex <= 0) {
            return false;
        }
        String localPart = email.substring(0, atIndex).trim().toLowerCase(Locale.ROOT);
        if (localPart.isEmpty()) {
            return false;
        }
        return password.toLowerCase(Locale.ROOT).contains(localPart);
    }
}
