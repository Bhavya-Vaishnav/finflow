package com.finflow.identity.shared.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import org.junit.jupiter.api.Test;

class JwtKeyRegistryTest {

    @Test
    void loadsMultipleKeysAndExposesOnlyPublicParameters() {
        RSAKey primary = JwtKeyRegistry.generateKeyWithId("key-1");
        RSAKey secondary = JwtKeyRegistry.generateKeyWithId("key-2");
        String jwksJson = new JWKSet(List.of(primary, secondary)).toString(false);

        JwtKeyRegistry registry = new JwtKeyRegistry(jwksJson, true);

        assertThat(registry.activeSigningKey().keyId()).isEqualTo("key-1");
        assertThat(registry.findPublicKey("key-1")).isPresent();
        assertThat(registry.findPublicKey("key-2")).isPresent();
        assertThat(registry.findPublicKey("missing")).isEmpty();

        Map<String, Object> publicSet = registry.publicJwkSet();
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> keys = (List<Map<String, Object>>) publicSet.get("keys");
        assertThat(keys).hasSize(2);
        for (Map<String, Object> key : keys) {
            assertThat(key).containsKeys("kty", "kid", "n", "e", "alg", "use");
            assertThat(key).doesNotContainKeys("d", "p", "q", "dp", "dq", "qi");
        }
    }

    @Test
    void generatesEphemeralKeyOutsideProduction() {
        JwtKeyRegistry registry = new JwtKeyRegistry("", false);
        assertThat(registry.activeSigningKey().keyId()).startsWith("dev-");
        assertThat(registry.findPublicKey(registry.activeSigningKey().keyId())).isPresent();
    }

    @Test
    void failsFastInProductionWhenKeysAreMissingOrInvalid() {
        assertThatThrownBy(() -> new JwtKeyRegistry("", true))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_SIGNING_KEYS_JSON");
        assertThatThrownBy(() -> new JwtKeyRegistry("not-json", true))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new JwtKeyRegistry("{\"keys\":[]}", true))
                .isInstanceOf(IllegalStateException.class);

        RSAKey publicOnly = JwtKeyRegistry.generateKeyWithId("pub-only").toPublicJWK();
        String publicOnlyJson = new JWKSet(publicOnly).toString(false);
        assertThatThrownBy(() -> new JwtKeyRegistry(publicOnlyJson, true))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("private");

        RSAKey first = JwtKeyRegistry.generateKeyWithId("dup-kid");
        RSAKey duplicate = JwtKeyRegistry.generateKeyWithId("dup-kid");
        String dupJson = new JWKSet(List.of(first, duplicate)).toString(false);
        assertThatThrownBy(() -> new JwtKeyRegistry(dupJson, true))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Duplicate");
    }
}
