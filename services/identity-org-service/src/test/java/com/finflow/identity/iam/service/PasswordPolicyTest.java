package com.finflow.identity.iam.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Set;

import com.finflow.identity.shared.exception.ApiException;
import com.finflow.identity.shared.exception.ErrorCode;
import org.junit.jupiter.api.Test;

class PasswordPolicyTest {

    private final PasswordPolicy policy = new PasswordPolicy(Set.of("correcthorsebatterystaple")::contains);

    @Test
    void acceptsPassphraseWithoutCompositionRules() {
        policy.validate("quiet lantern river stone", "anita@finflow.in");
        policy.validate("a".repeat(72), "owner@finflow.in");
    }

    @Test
    void rejectsShortOrOversizedUtf8Passwords() {
        assertWeak("short123456", "owner@finflow.in");
        assertWeak("a".repeat(73), "owner@finflow.in");
        // Each '₹' character is 3 UTF-8 bytes: 25 * 3 = 75 bytes > 72 bytes despite only 25 characters.
        assertWeak("₹".repeat(25), "owner@finflow.in");
    }

    @Test
    void rejectsPasswordContainingEmailLocalPartOrCommonWord() {
        assertWeak("MyAnitaSecretPass!", "anita@finflow.in");
        assertWeak("my-anita.sharma-pass", "anita.sharma@finflow.in");
        assertWeak("correcthorsebatterystaple", "owner@finflow.in");
    }

    private void assertWeak(String password, String email) {
        assertThatThrownBy(() -> policy.validate(password, email))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.errorCode()).isEqualTo(ErrorCode.WEAK_PASSWORD));
    }
}
