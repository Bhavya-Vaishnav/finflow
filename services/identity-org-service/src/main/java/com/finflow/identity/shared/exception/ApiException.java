package com.finflow.identity.shared.exception;

import java.util.List;
import java.util.Objects;

/** Application exception mapped directly to an RFC 9457 Problem Details response. */
public class ApiException extends RuntimeException {

    private final ErrorCode errorCode;
    private final List<FieldViolation> violations;

    public ApiException(ErrorCode errorCode, String detail) {
        this(errorCode, detail, List.of());
    }

    public ApiException(ErrorCode errorCode, String detail, List<FieldViolation> violations) {
        super(detail);
        this.errorCode = Objects.requireNonNull(errorCode, "errorCode must not be null");
        this.violations = violations == null ? List.of() : List.copyOf(violations);
    }

    public ErrorCode errorCode() {
        return errorCode;
    }

    public List<FieldViolation> violations() {
        return violations;
    }
}
