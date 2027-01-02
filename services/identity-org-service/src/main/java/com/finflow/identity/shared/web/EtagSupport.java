package com.finflow.identity.shared.web;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.finflow.identity.shared.exception.ApiException;
import com.finflow.identity.shared.exception.ErrorCode;

/** Strong ETag and If-Match precondition handling for optimistic concurrency (FR-PLATFORM-011). */
public final class EtagSupport {

    private static final Pattern STRONG_ETAG = Pattern.compile("^\"([0-9]+)\"$");

    private EtagSupport() {
    }

    public static String format(long version) {
        if (version < 0) {
            throw new IllegalArgumentException("version must not be negative");
        }
        return "\"" + version + "\"";
    }

    public static long parseIfMatch(String header) {
        if (header == null || header.isBlank()) {
            throw new ApiException(ErrorCode.PRECONDITION_REQUIRED, "If-Match header is required");
        }
        Matcher matcher = STRONG_ETAG.matcher(header.trim());
        if (!matcher.matches()) {
            throw new ApiException(ErrorCode.INVALID_PARAMETER, "If-Match header must be a quoted version ETag");
        }
        try {
            return Long.parseLong(matcher.group(1));
        } catch (NumberFormatException ex) {
            throw new ApiException(ErrorCode.INVALID_PARAMETER, "If-Match header version is out of range");
        }
    }

    public static void assertMatches(String ifMatchHeader, long currentVersion) {
        long expectedVersion = parseIfMatch(ifMatchHeader);
        if (expectedVersion != currentVersion) {
            throw new ApiException(ErrorCode.PRECONDITION_FAILED,
                    "Resource has been modified; reload and retry with the latest ETag");
        }
    }
}
