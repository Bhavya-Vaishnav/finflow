package com.finflow.identity.shared.exception;

import java.net.URI;
import java.util.List;
import java.util.UUID;

import com.finflow.common.correlation.CorrelationId;
import org.slf4j.MDC;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;

/** Builds RFC 9457 Problem Details payloads compliant with FR-PLATFORM-001 and NFR-SEC-012. */
@Component
public class ProblemResponseFactory {

    public ProblemDetail create(ErrorCode errorCode, String detail) {
        return create(errorCode, detail, List.of());
    }

    public ProblemDetail create(ErrorCode errorCode, String detail, List<FieldViolation> violations) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(errorCode.status(), detail);
        problem.setType(URI.create(errorCode.problemTypeUri()));
        problem.setTitle(errorCode.title());
        problem.setProperty("code", errorCode.name());
        problem.setProperty("correlationId", currentCorrelationId());
        problem.setProperty("violations", violations == null ? List.of() : List.copyOf(violations));
        return problem;
    }

    private static String currentCorrelationId() {
        String correlationId = MDC.get(CorrelationId.MDC_KEY);
        if (correlationId == null || correlationId.isBlank()) {
            return UUID.randomUUID().toString();
        }
        return correlationId;
    }
}
