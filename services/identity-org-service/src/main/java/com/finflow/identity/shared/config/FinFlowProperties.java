package com.finflow.identity.shared.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "finflow")
public record FinFlowProperties(String serviceName, Jwt jwt) {

    public FinFlowProperties {
        if (serviceName == null || serviceName.isBlank()) {
            serviceName = "identity-org-service";
        }
        if (jwt == null) {
            throw new IllegalArgumentException("finflow.jwt configuration must be provided");
        }
    }

    public record Jwt(
            String issuer,
            String audience,
            Duration accessTokenTtl,
            Duration refreshTokenTtl,
            Duration refreshFamilyTtl,
            Duration clockSkew,
            String signingKeysJson) {

        public Jwt {
            if (issuer == null || issuer.isBlank()) {
                throw new IllegalArgumentException("finflow.jwt.issuer must not be blank");
            }
            if (audience == null || audience.isBlank()) {
                throw new IllegalArgumentException("finflow.jwt.audience must not be blank");
            }
            if (accessTokenTtl == null || accessTokenTtl.isNegative() || accessTokenTtl.isZero()) {
                accessTokenTtl = Duration.ofMinutes(15);
            }
            if (refreshTokenTtl == null || refreshTokenTtl.isNegative() || refreshTokenTtl.isZero()) {
                refreshTokenTtl = Duration.ofDays(7);
            }
            if (refreshFamilyTtl == null || refreshFamilyTtl.isNegative() || refreshFamilyTtl.isZero()) {
                refreshFamilyTtl = Duration.ofDays(30);
            }
            if (clockSkew == null || clockSkew.isNegative()) {
                clockSkew = Duration.ofSeconds(30);
            }
            if (clockSkew.compareTo(Duration.ofSeconds(30)) > 0) {
                throw new IllegalArgumentException("finflow.jwt.clock-skew must not exceed 30 seconds");
            }
        }
    }
}
