package com.finflow.identity.shared.security;

import java.io.IOException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/** Populates organizationId and userId in SLF4J MDC for structured request logs (NFR-OBS-001). */
public class TenantMdcFilter extends OncePerRequestFilter {

    public static final String ORG_ID_MDC_KEY = "organizationId";
    public static final String USER_ID_MDC_KEY = "userId";

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof AuthenticatedPrincipal principal) {
            try (MDC.MDCCloseable ignoredOrg = MDC.putCloseable(ORG_ID_MDC_KEY, principal.organizationId().toString());
                    MDC.MDCCloseable ignoredUser = MDC.putCloseable(USER_ID_MDC_KEY, principal.userId().toString())) {
                filterChain.doFilter(request, response);
            }
        } else {
            filterChain.doFilter(request, response);
        }
    }
}
