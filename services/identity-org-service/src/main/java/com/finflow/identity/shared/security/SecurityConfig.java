package com.finflow.identity.shared.security;

import java.security.interfaces.RSAPublicKey;
import java.time.Clock;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.finflow.identity.shared.config.FinFlowProperties;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.proc.JWSKeySelector;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jwt.proc.DefaultJWTProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Deny-by-default stateless JWT security configuration (FR-IDENTITY-006/013, NFR-SEC-001/002/011).
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private static final int BCRYPT_COST = 12;

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtDecoder jwtDecoder,
            ProblemAuthenticationEntryPoint authenticationEntryPoint,
            ProblemAccessDeniedHandler accessDeniedHandler) {
        JwtAuthenticationConverter jwtAuthConverter = new JwtAuthenticationConverter();
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .headers(headers -> headers
                        .contentTypeOptions(Customizer.withDefaults())
                        .cacheControl(Customizer.withDefaults())
                        .frameOptions(HeadersConfigurer.FrameOptionsConfig::deny))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.GET,
                                "/actuator/health",
                                "/actuator/health/**",
                                "/actuator/prometheus",
                                "/.well-known/jwks.json")
                        .permitAll()
                        .requestMatchers(HttpMethod.POST,
                                "/api/v1/organizations",
                                "/api/v1/auth/login",
                                "/api/v1/auth/refresh",
                                "/api/v1/auth/verify-email",
                                "/api/v1/auth/verify-email/resend",
                                "/api/v1/auth/accept-invitation",
                                "/api/v1/auth/password/forgot",
                                "/api/v1/auth/password/reset")
                        .permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth2 -> oauth2
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler)
                        .jwt(jwt -> jwt
                                .decoder(jwtDecoder)
                                .jwtAuthenticationConverter(jwtAuthConverter)))
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                .addFilterAfter(new TenantMdcFilter(), BearerTokenAuthenticationFilter.class)
                .build();
    }

    /** Pins verification strictly to RS256 and requires a known kid header (RFC 8725 / NFR-SEC-002). */
    @Bean
    JwtDecoder jwtDecoder(JwtKeyRegistry keyRegistry, FinFlowProperties properties, Clock clock) {
        DefaultJWTProcessor<SecurityContext> jwtProcessor = new DefaultJWTProcessor<>();
        jwtProcessor.setJWSKeySelector(rs256KeySelector(keyRegistry));
        // Clear default Nimbus claim verifier; Spring Security validators enforce issuer, audience, clock skew, and claims.
        jwtProcessor.setJWTClaimsSetVerifier((claims, context) -> {
        });

        NimbusJwtDecoder decoder = new NimbusJwtDecoder(jwtProcessor);
        FinFlowProperties.Jwt jwtProps = properties.jwt();

        JwtTimestampValidator timestampValidator = new JwtTimestampValidator(jwtProps.clockSkew());
        timestampValidator.setClock(clock);

        OAuth2TokenValidator<Jwt> validator = new DelegatingOAuth2TokenValidator<>(
                timestampValidator,
                new JwtIssuerValidator(jwtProps.issuer()),
                requiredClaimsValidator(jwtProps.audience()));
        decoder.setJwtValidator(validator);
        return decoder;
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(BCRYPT_COST);
    }

    private static JWSKeySelector<SecurityContext> rs256KeySelector(JwtKeyRegistry keyRegistry) {
        return (JWSHeader header, SecurityContext context) -> {
            if (!JWSAlgorithm.RS256.equals(header.getAlgorithm())) {
                return List.of();
            }
            String keyId = header.getKeyID();
            if (keyId == null || keyId.isBlank()) {
                return List.of();
            }
            Optional<RSAPublicKey> publicKey = keyRegistry.findPublicKey(keyId);
            return publicKey.<List<java.security.Key>>map(List::of).orElse(List.of());
        };
    }

    private static OAuth2TokenValidator<Jwt> requiredClaimsValidator(String expectedAudience) {
        OAuth2Error invalidToken = new OAuth2Error("invalid_token", "Access token failed claim validation", null);
        return jwt -> {
            if (jwt.getAudience() == null || !jwt.getAudience().contains(expectedAudience)) {
                return OAuth2TokenValidatorResult.failure(invalidToken);
            }
            if (!isUuid(jwt.getSubject()) || !isUuid(jwt.getClaimAsString(JwtAuthenticationConverter.ORG_CLAIM))) {
                return OAuth2TokenValidatorResult.failure(invalidToken);
            }
            if (jwt.getId() == null || jwt.getId().isBlank()) {
                return OAuth2TokenValidatorResult.failure(invalidToken);
            }
            if (jwt.getIssuedAt() == null || jwt.getExpiresAt() == null) {
                return OAuth2TokenValidatorResult.failure(invalidToken);
            }
            Object roles = jwt.getClaim(JwtAuthenticationConverter.ROLES_CLAIM);
            if (!(roles instanceof Collection<?> roleList) || roleList.isEmpty()) {
                return OAuth2TokenValidatorResult.failure(invalidToken);
            }
            for (Object role : roleList) {
                if (!(role instanceof String roleName) || !isKnownRole(roleName)) {
                    return OAuth2TokenValidatorResult.failure(invalidToken);
                }
            }
            return OAuth2TokenValidatorResult.success();
        };
    }

    private static boolean isUuid(String value) {
        if (value == null || value.isBlank()) {
            return false;
        }
        try {
            UUID.fromString(value);
            return true;
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    private static boolean isKnownRole(String name) {
        try {
            Role.valueOf(name);
            return true;
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }
}
