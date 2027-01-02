package com.finflow.identity.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PiiMaskerTest {

    @Test
    void masksEmailKeepingInitialAndDomain() {
        assertThat(PiiMasker.maskEmail("anita.sharma@finflow.in")).isEqualTo("a***@finflow.in");
        assertThat(PiiMasker.maskEmail("a@example.com")).isEqualTo("a***@example.com");
        assertThat(PiiMasker.maskEmail("invalid-email")).isEqualTo("***");
        assertThat(PiiMasker.maskEmail("@example.com")).isEqualTo("***");
        assertThat(PiiMasker.maskEmail(null)).isNull();
        assertThat(PiiMasker.maskEmail("  ")).isEqualTo("  ");
    }

    @Test
    void masksPhoneKeepingLastThreeDigits() {
        assertThat(PiiMasker.maskPhone("+91-98765-43210")).isEqualTo("***210");
        assertThat(PiiMasker.maskPhone("123")).isEqualTo("***");
        assertThat(PiiMasker.maskPhone("12")).isEqualTo("***");
        assertThat(PiiMasker.maskPhone(null)).isNull();
    }
}
