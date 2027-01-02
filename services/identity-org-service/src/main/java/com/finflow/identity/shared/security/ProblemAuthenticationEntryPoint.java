package com.finflow.identity.shared.security;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

import com.finflow.identity.shared.exception.ErrorCode;
import com.finflow.identity.shared.exception.ProblemResponseFactory;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/** Writes RFC 9457 401 Problem Details responses for authentication failures. */
@Component
public class ProblemAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final ProblemResponseFactory problemFactory;
    private final ObjectMapper objectMapper;

    public ProblemAuthenticationEntryPoint(ProblemResponseFactory problemFactory, ObjectMapper objectMapper) {
        this.problemFactory = problemFactory;
        this.objectMapper = objectMapper;
    }

    @Override
    public void commence(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException authException) throws IOException {
        boolean expired = isExpired(authException);
        ErrorCode errorCode = expired ? ErrorCode.TOKEN_EXPIRED : ErrorCode.AUTHENTICATION_FAILED;
        String detail = expired ? "Access token has expired" : "Authentication failed";
        ProblemDetail problem = problemFactory.create(errorCode, detail);
        response.setStatus(errorCode.status().value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(response.getWriter(), problem);
    }

    private static boolean isExpired(AuthenticationException authException) {
        if (authException instanceof OAuth2AuthenticationException oauth2
                && oauth2.getError() != null
                && containsExpired(oauth2.getError().getDescription())) {
            return true;
        }
        Throwable cursor = authException;
        while (cursor != null) {
            if (containsExpired(cursor.getMessage())) {
                return true;
            }
            cursor = cursor.getCause();
        }
        return false;
    }

    private static boolean containsExpired(String text) {
        return text != null && text.toLowerCase(Locale.ROOT).contains("expired");
    }
}
