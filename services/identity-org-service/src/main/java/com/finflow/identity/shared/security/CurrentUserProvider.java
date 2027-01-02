package com.finflow.identity.shared.security;

import java.util.Optional;

import com.finflow.identity.shared.exception.ApiException;
import com.finflow.identity.shared.exception.ErrorCode;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component
public class CurrentUserProvider {

    public Optional<AuthenticatedPrincipal> findCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof AuthenticatedPrincipal principal) {
            return Optional.of(principal);
        }
        return Optional.empty();
    }

    public AuthenticatedPrincipal requireCurrentUser() {
        return findCurrentUser()
                .orElseThrow(() -> new ApiException(ErrorCode.AUTHENTICATION_FAILED, "Authentication is required"));
    }
}
