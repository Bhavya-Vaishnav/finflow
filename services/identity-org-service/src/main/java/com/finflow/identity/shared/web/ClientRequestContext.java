package com.finflow.identity.shared.web;

import java.util.UUID;

import com.finflow.common.correlation.CorrelationId;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.MDC;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/** Extracts safe request metadata for audit logging without leaking raw headers into domain layers. */
public record ClientRequestContext(String clientIp, String userAgent, String correlationId) {

    private static final int USER_AGENT_MAX_LENGTH = 500;

    public static ClientRequestContext current() {
        String correlationId = MDC.get(CorrelationId.MDC_KEY);
        if (correlationId == null || correlationId.isBlank()) {
            correlationId = UUID.randomUUID().toString();
        }
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            return from(attributes.getRequest(), correlationId);
        }
        return new ClientRequestContext(null, null, correlationId);
    }

    public static ClientRequestContext from(HttpServletRequest request, String correlationId) {
        String ip = request == null ? null : request.getRemoteAddr();
        String userAgent = request == null ? null : request.getHeader("User-Agent");
        if (userAgent != null && userAgent.length() > USER_AGENT_MAX_LENGTH) {
            userAgent = userAgent.substring(0, USER_AGENT_MAX_LENGTH);
        }
        String resolvedCorrelationId = (correlationId == null || correlationId.isBlank())
                ? CorrelationId.resolve(request == null ? null : request.getHeader(CorrelationId.HEADER))
                : correlationId;
        return new ClientRequestContext(ip, userAgent, resolvedCorrelationId);
    }
}
