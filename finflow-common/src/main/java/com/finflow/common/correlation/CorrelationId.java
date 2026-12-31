package com.finflow.common.correlation;

import java.util.UUID;
import java.util.regex.Pattern;

/** Correlation identifier rules of FR-PLATFORM-007. */
public final class CorrelationId {

    public static final String HEADER = "X-Correlation-ID";
    public static final String MDC_KEY = "correlationId";

    private static final Pattern VALID = Pattern.compile("[A-Za-z0-9_-]{1,64}");

    private CorrelationId() {
    }

    /** Returns the inbound value when it is valid, otherwise a new UUID. */
    public static String resolve(String inbound) {
        if (inbound != null && VALID.matcher(inbound).matches()) {
            return inbound;
        }
        return UUID.randomUUID().toString();
    }
}
