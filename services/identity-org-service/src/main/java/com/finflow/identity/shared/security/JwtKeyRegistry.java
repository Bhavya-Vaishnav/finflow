package com.finflow.identity.shared.security;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.text.ParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.finflow.identity.shared.config.FinFlowProperties;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

/**
 * Holds RSA signing keys loaded from JWT_SIGNING_KEYS_JSON (standard JWKS format).
 * Supports two or more simultaneously valid keys for zero-downtime key rotation (FR-IDENTITY-007).
 * Fails fast in the prod profile if valid signing keys are missing.
 */
@Component
public class JwtKeyRegistry {

    private static final Logger log = LoggerFactory.getLogger(JwtKeyRegistry.class);
    private static final int MIN_RSA_KEY_BITS = 2048;

    private final SigningKey activeKey;
    private final Map<String, RSAKey> keysById;
    private final JWKSet publicJwkSet;

    @Autowired
    public JwtKeyRegistry(FinFlowProperties properties, Environment environment) {
        this(properties.jwt().signingKeysJson(), environment.acceptsProfiles(Profiles.of("prod")));
    }

    JwtKeyRegistry(String signingKeysJson, boolean production) {
        List<RSAKey> loadedKeys = loadKeys(signingKeysJson, production);
        Map<String, RSAKey> indexed = new LinkedHashMap<>();
        List<JWK> publicKeys = new ArrayList<>(loadedKeys.size());
        for (RSAKey key : loadedKeys) {
            if (indexed.putIfAbsent(key.getKeyID(), key) != null) {
                throw new IllegalStateException("Duplicate JWT signing key id: " + key.getKeyID());
            }
            publicKeys.add(key.toPublicJWK());
        }
        RSAKey primary = loadedKeys.getFirst();
        try {
            this.activeKey = new SigningKey(primary.getKeyID(), primary.toRSAPrivateKey(), primary.toRSAPublicKey());
        } catch (JOSEException ex) {
            throw new IllegalStateException("Failed to extract RSA key material for active signing key", ex);
        }
        this.keysById = Collections.unmodifiableMap(indexed);
        this.publicJwkSet = new JWKSet(publicKeys);
    }

    public SigningKey activeSigningKey() {
        return activeKey;
    }

    public Optional<RSAPublicKey> findPublicKey(String keyId) {
        if (keyId == null || keyId.isBlank()) {
            return Optional.empty();
        }
        RSAKey key = keysById.get(keyId);
        if (key == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(key.toRSAPublicKey());
        } catch (JOSEException ex) {
            throw new IllegalStateException("Failed to extract RSA public key for kid=" + keyId, ex);
        }
    }

    /** Returns only public JWK parameters suitable for exposure at /.well-known/jwks.json. */
    public Map<String, Object> publicJwkSet() {
        return publicJwkSet.toJSONObject();
    }

    public record SigningKey(String keyId, RSAPrivateKey privateKey, RSAPublicKey publicKey) {
    }

    private static List<RSAKey> loadKeys(String signingKeysJson, boolean production) {
        if (signingKeysJson == null || signingKeysJson.isBlank()) {
            if (production) {
                throw new IllegalStateException(
                        "JWT_SIGNING_KEYS_JSON must be configured with valid RSA signing keys in production");
            }
            log.warn("No JWT_SIGNING_KEYS_JSON configured; generated ephemeral RSA-2048 signing key for non-production use");
            return List.of(generateEphemeralKey());
        }
        JWKSet parsed;
        try {
            parsed = JWKSet.parse(signingKeysJson);
        } catch (ParseException ex) {
            throw new IllegalStateException("JWT_SIGNING_KEYS_JSON is not a valid JWK Set", ex);
        }
        List<JWK> rawKeys = parsed.getKeys();
        if (rawKeys.isEmpty()) {
            throw new IllegalStateException("JWT_SIGNING_KEYS_JSON must contain at least one RSA signing key");
        }
        List<RSAKey> validated = new ArrayList<>(rawKeys.size());
        for (JWK jwk : rawKeys) {
            validated.add(validateSigningKey(jwk));
        }
        return validated;
    }

    private static RSAKey validateSigningKey(JWK jwk) {
        if (!(jwk instanceof RSAKey rsaKey)) {
            throw new IllegalStateException("Every JWT signing key must be an RSA key");
        }
        if (rsaKey.getKeyID() == null || rsaKey.getKeyID().isBlank()) {
            throw new IllegalStateException("Every JWT signing key must declare a non-blank kid");
        }
        if (!rsaKey.isPrivate()) {
            throw new IllegalStateException("JWT signing key must contain private key parameters for kid="
                    + rsaKey.getKeyID());
        }
        if (rsaKey.getAlgorithm() != null && !JWSAlgorithm.RS256.equals(rsaKey.getAlgorithm())) {
            throw new IllegalStateException("JWT signing key algorithm must be RS256 for kid=" + rsaKey.getKeyID());
        }
        if (rsaKey.size() < MIN_RSA_KEY_BITS) {
            throw new IllegalStateException("JWT signing key must be at least 2048 bits for kid="
                    + rsaKey.getKeyID());
        }
        return new RSAKey.Builder(rsaKey)
                .algorithm(JWSAlgorithm.RS256)
                .keyUse(KeyUse.SIGNATURE)
                .build();
    }

    static RSAKey generateEphemeralKey() {
        return generateKeyWithId("dev-" + UUID.randomUUID());
    }

    static RSAKey generateKeyWithId(String keyId) {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(MIN_RSA_KEY_BITS);
            KeyPair keyPair = generator.generateKeyPair();
            return new RSAKey.Builder((RSAPublicKey) keyPair.getPublic())
                    .privateKey((RSAPrivateKey) keyPair.getPrivate())
                    .keyID(keyId)
                    .keyUse(KeyUse.SIGNATURE)
                    .algorithm(JWSAlgorithm.RS256)
                    .build();
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("RSA algorithm unavailable", ex);
        }
    }
}
