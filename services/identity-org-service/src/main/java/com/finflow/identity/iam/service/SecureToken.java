package com.finflow.identity.iam.service;

import java.util.Arrays;
import java.util.Objects;

/** Pairs an opaque raw token (for outbound delivery only) with its 32-byte SHA-256 hash. */
public record SecureToken(String rawToken, byte[] sha256Hash) {

    public SecureToken {
        Objects.requireNonNull(rawToken, "rawToken must not be null");
        Objects.requireNonNull(sha256Hash, "sha256Hash must not be null");
        if (sha256Hash.length != 32) {
            throw new IllegalArgumentException("sha256Hash must be 32 bytes");
        }
        sha256Hash = Arrays.copyOf(sha256Hash, sha256Hash.length);
    }

    @Override
    public byte[] sha256Hash() {
        return Arrays.copyOf(sha256Hash, sha256Hash.length);
    }
}
