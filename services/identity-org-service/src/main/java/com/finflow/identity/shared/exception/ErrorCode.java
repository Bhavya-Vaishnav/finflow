package com.finflow.identity.shared.exception;

import java.util.Locale;

import org.springframework.http.HttpStatus;

/** Stable machine-readable error codes mapped to HTTP statuses (SRS Section 10.1). */
public enum ErrorCode {
    VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "Validation failed"),
    INVALID_REQUEST(HttpStatus.BAD_REQUEST, "Invalid request"),
    INVALID_PARAMETER(HttpStatus.BAD_REQUEST, "Invalid parameter"),
    INVALID_DATE_RANGE(HttpStatus.BAD_REQUEST, "Invalid date range"),
    AUTHENTICATION_FAILED(HttpStatus.UNAUTHORIZED, "Authentication failed"),
    TOKEN_EXPIRED(HttpStatus.UNAUTHORIZED, "Token expired"),
    ACCESS_DENIED(HttpStatus.FORBIDDEN, "Access denied"),
    NOT_FOUND(HttpStatus.NOT_FOUND, "Resource not found"),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "Method not allowed"),
    CONFLICT(HttpStatus.CONFLICT, "Resource conflict"),
    EMAIL_ALREADY_EXISTS(HttpStatus.CONFLICT, "Email already exists"),
    DUPLICATE_CODE(HttpStatus.CONFLICT, "Duplicate code"),
    INVALID_STATE_TRANSITION(HttpStatus.CONFLICT, "Invalid state transition"),
    LAST_OWNER_PROTECTED(HttpStatus.CONFLICT, "Last active owner cannot be removed or deactivated"),
    HEAD_OFFICE_PROTECTED(HttpStatus.CONFLICT, "Head office branch cannot be deactivated"),
    IMMUTABLE_FIELD(HttpStatus.CONFLICT, "Field cannot be modified after registration"),
    PRECONDITION_FAILED(HttpStatus.PRECONDITION_FAILED, "Precondition failed"),
    UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Unsupported media type"),
    PAYLOAD_TOO_LARGE(HttpStatus.CONTENT_TOO_LARGE, "Payload too large"),
    BUSINESS_RULE_VIOLATION(HttpStatus.UNPROCESSABLE_CONTENT, "Business rule violation"),
    INVALID_PAN(HttpStatus.UNPROCESSABLE_CONTENT, "Invalid PAN format"),
    INVALID_GSTIN(HttpStatus.UNPROCESSABLE_CONTENT, "Invalid GSTIN format"),
    INVALID_STATE_CODE(HttpStatus.UNPROCESSABLE_CONTENT, "Invalid state code"),
    WEAK_PASSWORD(HttpStatus.UNPROCESSABLE_CONTENT, "Password does not meet security policy"),
    INVALID_CURRENT_PASSWORD(HttpStatus.UNPROCESSABLE_CONTENT, "Current password is invalid"),
    TOKEN_INVALID_OR_EXPIRED(HttpStatus.UNPROCESSABLE_CONTENT, "Token is invalid or expired"),
    INVALID_TIMEZONE(HttpStatus.UNPROCESSABLE_CONTENT, "Unsupported time zone"),
    BRANCH_INACTIVE(HttpStatus.UNPROCESSABLE_CONTENT, "Branch is inactive"),
    PRECONDITION_REQUIRED(HttpStatus.PRECONDITION_REQUIRED, "Precondition required"),
    RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS, "Too many requests"),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Internal server error");

    private final HttpStatus status;
    private final String title;

    ErrorCode(HttpStatus status, String title) {
        this.status = status;
        this.title = title;
    }

    public HttpStatus status() {
        return status;
    }

    public String title() {
        return title;
    }

    public String problemTypeUri() {
        return "https://finflow.dev/problems/" + name().toLowerCase(Locale.ROOT).replace('_', '-');
    }
}
