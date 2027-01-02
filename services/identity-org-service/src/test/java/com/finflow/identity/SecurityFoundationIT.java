package com.finflow.identity;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import com.finflow.common.correlation.CorrelationId;
import com.finflow.identity.shared.security.AuthenticatedPrincipal;
import com.finflow.identity.shared.security.CurrentUserProvider;
import com.finflow.identity.shared.security.Role;
import com.finflow.identity.shared.web.EtagSupport;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSSigner;
import com.nimbusds.jose.PlainHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.PlainJWT;
import com.nimbusds.jwt.SignedJWT;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Verifies strict RS256 JWT validation, RFC 9457 errors, headers, and MDC propagation (NFR-SEC-002/010/011/012). */
@Import(SecurityFoundationIT.ProbeController.class)
@ExtendWith(OutputCaptureExtension.class)
class SecurityFoundationIT extends AbstractPostgresIT {

    private static final String ISSUER = "https://identity.finflow.test";
    private static final String AUDIENCE = "finflow-api-test";
    private static final RSAKey PRIMARY_KEY = generateRsaKey("key-primary");
    private static final RSAKey SECONDARY_KEY = generateRsaKey("key-secondary");
    private static final RSAKey UNKNOWN_KEY = generateRsaKey("key-unknown");
    private static final String JWKS_JSON = new JWKSet(List.of(PRIMARY_KEY, SECONDARY_KEY))
            .toString(false);

    private final HttpClient client = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @LocalServerPort
    private int port;

    @DynamicPropertySource
    static void jwtProperties(DynamicPropertyRegistry registry) {
        registry.add("finflow.jwt.issuer", () -> ISSUER);
        registry.add("finflow.jwt.audience", () -> AUDIENCE);
        registry.add("finflow.jwt.signing-keys-json", () -> JWKS_JSON);
    }

    @Test
    void rejectsMissingTokenWithRfc9457AndSecurityHeaders() throws Exception {
        HttpResponse<String> response = get("/_test/me", null, "corr-unauth-1");

        assertThat(response.statusCode()).isEqualTo(401);
        assertThat(response.headers().firstValue("Content-Type").orElse(""))
                .startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat(response.headers().firstValue("Cache-Control").orElse("")).contains("no-store");
        assertThat(response.headers().firstValue("X-Content-Type-Options")).contains("nosniff");
        assertThat(response.headers().firstValue(CorrelationId.HEADER)).contains("corr-unauth-1");

        JsonNode body = objectMapper.readTree(response.body());
        assertThat(body.get("code").asString()).isEqualTo("AUTHENTICATION_FAILED");
        assertThat(body.get("correlationId").asString()).isEqualTo("corr-unauth-1");
        assertThat(body.get("status").asInt()).isEqualTo(401);
        assertThat(body.get("violations").isArray()).isTrue();
    }

    @Test
    void acceptsValidTokensSignedByPrimaryAndRotatedKeysAndSetsMdc(CapturedOutput output) throws Exception {
        UUID userId = UUID.randomUUID();
        UUID orgId = UUID.randomUUID();
        String primaryToken = mintRs256(PRIMARY_KEY, PRIMARY_KEY.getKeyID(), ISSUER, AUDIENCE,
                userId.toString(), orgId.toString(), List.of("ORG_OWNER"), Instant.now().plusSeconds(300),
                JWSAlgorithm.RS256);
        String rotatedToken = mintRs256(SECONDARY_KEY, SECONDARY_KEY.getKeyID(), ISSUER, AUDIENCE,
                userId.toString(), orgId.toString(), List.of("AUDITOR"), Instant.now().plusSeconds(300),
                JWSAlgorithm.RS256);

        HttpResponse<String> first = get("/_test/me", primaryToken, "corr-ok-1");
        assertThat(first.statusCode()).isEqualTo(200);
        assertThat(first.body()).contains(userId.toString()).contains(orgId.toString());
        assertThat(output.getOut())
                .contains("\"organizationId\":\"" + orgId + "\"")
                .contains("\"userId\":\"" + userId + "\"");

        HttpResponse<String> second = get("/_test/audit", rotatedToken, "corr-ok-2");
        assertThat(second.statusCode()).isEqualTo(200);
    }

    @Test
    void rejectsExpiredWrongIssuerWrongAudienceBadAlgAndInvalidClaims() throws Exception {
        String userId = UUID.randomUUID().toString();
        String orgId = UUID.randomUUID().toString();
        Instant validExp = Instant.now().plusSeconds(300);

        String expired = mintRs256(PRIMARY_KEY, PRIMARY_KEY.getKeyID(), ISSUER, AUDIENCE,
                userId, orgId, List.of("ORG_OWNER"), Instant.now().minusSeconds(120), JWSAlgorithm.RS256);
        HttpResponse<String> expiredResponse = get("/_test/me", expired, "corr-exp");
        assertThat(expiredResponse.statusCode()).isEqualTo(401);
        assertThat(objectMapper.readTree(expiredResponse.body()).get("code").asString()).isEqualTo("TOKEN_EXPIRED");

        List<String> rejectedTokens = List.of(
                mintRs256(PRIMARY_KEY, PRIMARY_KEY.getKeyID(), "https://wrong-issuer", AUDIENCE,
                        userId, orgId, List.of("ORG_OWNER"), validExp, JWSAlgorithm.RS256),
                mintRs256(PRIMARY_KEY, PRIMARY_KEY.getKeyID(), ISSUER, "wrong-audience",
                        userId, orgId, List.of("ORG_OWNER"), validExp, JWSAlgorithm.RS256),
                mintRs256(PRIMARY_KEY, PRIMARY_KEY.getKeyID(), ISSUER, AUDIENCE,
                        userId, orgId, List.of("ORG_OWNER"), validExp, JWSAlgorithm.RS384),
                mintRs256(PRIMARY_KEY, null, ISSUER, AUDIENCE,
                        userId, orgId, List.of("ORG_OWNER"), validExp, JWSAlgorithm.RS256),
                mintRs256(UNKNOWN_KEY, UNKNOWN_KEY.getKeyID(), ISSUER, AUDIENCE,
                        userId, orgId, List.of("ORG_OWNER"), validExp, JWSAlgorithm.RS256),
                mintRs256(PRIMARY_KEY, PRIMARY_KEY.getKeyID(), ISSUER, AUDIENCE,
                        userId, null, List.of("ORG_OWNER"), validExp, JWSAlgorithm.RS256),
                mintRs256(PRIMARY_KEY, PRIMARY_KEY.getKeyID(), ISSUER, AUDIENCE,
                        userId, orgId, List.of("SUPER_ADMIN"), validExp, JWSAlgorithm.RS256),
                mintHs256(userId, orgId, validExp),
                mintUnsigned(userId, orgId, validExp));

        for (String token : rejectedTokens) {
            assertThat(get("/_test/me", token, "corr-bad").statusCode()).isEqualTo(401);
        }
    }

    @Test
    void enforcesMethodSecurityAndReturns403ProblemDetails() throws Exception {
        String accountantToken = mintRs256(PRIMARY_KEY, PRIMARY_KEY.getKeyID(), ISSUER, AUDIENCE,
                UUID.randomUUID().toString(), UUID.randomUUID().toString(),
                List.of(Role.ACCOUNTANT.name()), Instant.now().plusSeconds(300), JWSAlgorithm.RS256);

        HttpResponse<String> response = get("/_test/audit", accountantToken, "corr-deny-1");
        assertThat(response.statusCode()).isEqualTo(403);
        assertThat(response.headers().firstValue("Content-Type").orElse(""))
                .startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);

        JsonNode body = objectMapper.readTree(response.body());
        assertThat(body.get("code").asString()).isEqualTo("ACCESS_DENIED");
        assertThat(body.get("correlationId").asString()).isEqualTo("corr-deny-1");
    }

    @Test
    void rejectsUnknownJsonFieldsInvalidBodiesMissingIfMatchAndHides500Internals() throws Exception {
        String ownerToken = mintRs256(PRIMARY_KEY, PRIMARY_KEY.getKeyID(), ISSUER, AUDIENCE,
                UUID.randomUUID().toString(), UUID.randomUUID().toString(),
                List.of(Role.ORG_OWNER.name()), Instant.now().plusSeconds(300), JWSAlgorithm.RS256);

        HttpResponse<String> unknownProp = post("/_test/validate", ownerToken,
                "{\"name\":\"ok\",\"unexpected\":123}");
        assertThat(unknownProp.statusCode()).isEqualTo(400);
        assertThat(objectMapper.readTree(unknownProp.body()).get("code").asString()).isEqualTo("INVALID_REQUEST");
        assertThat(unknownProp.body()).doesNotContain("jackson").doesNotContain("UnrecognizedProperty");

        HttpResponse<String> validationFailed = post("/_test/validate", ownerToken, "{\"name\":\"\"}");
        assertThat(validationFailed.statusCode()).isEqualTo(400);
        JsonNode validationBody = objectMapper.readTree(validationFailed.body());
        assertThat(validationBody.get("code").asString()).isEqualTo("VALIDATION_FAILED");
        assertThat(validationBody.get("violations")).hasSize(1);
        assertThat(validationBody.get("violations").get(0).get("field").asString()).isEqualTo("name");

        HttpResponse<String> missingIfMatch = put("/_test/etag", ownerToken, null);
        assertThat(missingIfMatch.statusCode()).isEqualTo(428);
        assertThat(objectMapper.readTree(missingIfMatch.body()).get("code").asString())
                .isEqualTo("PRECONDITION_REQUIRED");

        HttpResponse<String> internalError = get("/_test/boom", ownerToken, "corr-500");
        assertThat(internalError.statusCode()).isEqualTo(500);
        JsonNode errorBody = objectMapper.readTree(internalError.body());
        assertThat(errorBody.get("code").asString()).isEqualTo("INTERNAL_ERROR");
        assertThat(errorBody.get("correlationId").asString()).isEqualTo("corr-500");
        assertThat(internalError.body()).doesNotContain("secret internal detail").doesNotContain("IllegalStateException");
    }

    private HttpResponse<String> get(String path, String bearerToken, String correlationId)
            throws IOException, InterruptedException {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .GET()
                .header(CorrelationId.HEADER, correlationId);
        if (bearerToken != null) {
            builder.header("Authorization", "Bearer " + bearerToken);
        }
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String path, String bearerToken, String jsonBody)
            throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                .header("Authorization", "Bearer " + bearerToken)
                .header("Content-Type", MediaType.APPLICATION_JSON_VALUE)
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> put(String path, String bearerToken, String ifMatch)
            throws IOException, InterruptedException {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .PUT(HttpRequest.BodyPublishers.noBody())
                .header("Authorization", "Bearer " + bearerToken);
        if (ifMatch != null) {
            builder.header("If-Match", ifMatch);
        }
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static RSAKey generateRsaKey(String keyId) {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            KeyPair pair = generator.generateKeyPair();
            return new RSAKey.Builder((RSAPublicKey) pair.getPublic())
                    .privateKey((RSAPrivateKey) pair.getPrivate())
                    .keyID(keyId)
                    .keyUse(KeyUse.SIGNATURE)
                    .algorithm(JWSAlgorithm.RS256)
                    .build();
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static String mintRs256(
            RSAKey signingKey,
            String keyId,
            String issuer,
            String audience,
            String subject,
            String orgId,
            List<String> roles,
            Instant expiresAt,
            JWSAlgorithm algorithm) throws JOSEException {
        Instant issuedAt = expiresAt.minusSeconds(300);
        JWTClaimsSet.Builder claims = new JWTClaimsSet.Builder()
                .issuer(issuer)
                .audience(audience)
                .subject(subject)
                .jwtID(UUID.randomUUID().toString())
                .issueTime(Date.from(issuedAt))
                .expirationTime(Date.from(expiresAt))
                .claim("roles", roles);
        if (orgId != null) {
            claims.claim("org", orgId);
        }
        JWSHeader.Builder header = new JWSHeader.Builder(algorithm);
        if (keyId != null) {
            header.keyID(keyId);
        }
        SignedJWT jwt = new SignedJWT(header.build(), claims.build());
        jwt.sign(new RSASSASigner(signingKey));
        return jwt.serialize();
    }

    private static String mintHs256(String subject, String orgId, Instant expiresAt) throws JOSEException {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer(ISSUER)
                .audience(AUDIENCE)
                .subject(subject)
                .jwtID(UUID.randomUUID().toString())
                .issueTime(Date.from(Instant.now()))
                .expirationTime(Date.from(expiresAt))
                .claim("org", orgId)
                .claim("roles", List.of("ORG_OWNER"))
                .build();
        SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.HS256).keyID("key-primary").build(), claims);
        JWSSigner signer = new MACSigner("0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8));
        jwt.sign(signer);
        return jwt.serialize();
    }

    private static String mintUnsigned(String subject, String orgId, Instant expiresAt) {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer(ISSUER)
                .audience(AUDIENCE)
                .subject(subject)
                .jwtID(UUID.randomUUID().toString())
                .issueTime(Date.from(Instant.now()))
                .expirationTime(Date.from(expiresAt))
                .claim("org", orgId)
                .claim("roles", List.of("ORG_OWNER"))
                .build();
        return new PlainJWT(new PlainHeader(), claims).serialize();
    }

    @RestController
    @RequestMapping("/_test")
    static class ProbeController {

        private static final Logger log = LoggerFactory.getLogger(ProbeController.class);
        private final CurrentUserProvider currentUserProvider;

        ProbeController(CurrentUserProvider currentUserProvider) {
            this.currentUserProvider = currentUserProvider;
        }

        @GetMapping("/me")
        String me() {
            AuthenticatedPrincipal principal = currentUserProvider.requireCurrentUser();
            log.info("probe authenticated call");
            return principal.userId() + ":" + principal.organizationId();
        }

        @GetMapping("/audit")
        @PreAuthorize("hasAuthority('AUDIT_READ')")
        String audit() {
            return "ok";
        }

        @PostMapping("/validate")
        String validate(@Valid @RequestBody ProbeRequest request) {
            return request.name();
        }

        @PutMapping("/etag")
        String etag(@RequestHeader(value = "If-Match", required = false) String ifMatch) {
            EtagSupport.assertMatches(ifMatch, 1L);
            return "updated";
        }

        @GetMapping("/boom")
        String boom() {
            throw new IllegalStateException("secret internal detail");
        }

        record ProbeRequest(@NotBlank String name) {
        }
    }
}
