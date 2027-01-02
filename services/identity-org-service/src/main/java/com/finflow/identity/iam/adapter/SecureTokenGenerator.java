package com.finflow.identity.iam.adapter;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Objects;

import com.finflow.identity.iam.service.SecureToken;
import com.finflow.identity.iam.service.TokenGenerator;
import org.springframework.stereotype.Component;

/** Generates 256-bit random Base64URL tokens paired with SHA-256 hashes (FR-IDENTITY-002/008/012). */
@Component
public class SecureTokenGenerator implements TokenGenerator {

    private static final int TOKEN_BYTES = 32;
    private static final Base64.Encoder URL_ENCODER = Base64.getUrlEncoder().withoutPadding();

    private final SecureRandom secureRandom = new SecureRandom();

    @Override
    public SecureToken generate() {
        byte[] bytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(bytes);
        String rawToken = URL_ENCODER.encodeToString(bytes);
        return new SecureToken(rawToken, hash(rawToken));
    }

    @Override
    public byte[] hash(String rawToken) {
        Objects.requireNonNull(rawToken, "rawToken must not be null");
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", ex);
        }
    }
}
