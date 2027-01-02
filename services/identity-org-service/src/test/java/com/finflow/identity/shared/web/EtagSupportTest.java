package com.finflow.identity.shared.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.finflow.identity.shared.exception.ApiException;
import com.finflow.identity.shared.exception.ErrorCode;
import org.junit.jupiter.api.Test;

class EtagSupportTest {

    @Test
    void formatsAndParsesStrongEtag() {
        assertThat(EtagSupport.format(0)).isEqualTo("\"0\"");
        assertThat(EtagSupport.format(42)).isEqualTo("\"42\"");
        assertThat(EtagSupport.parseIfMatch("\"42\"")).isEqualTo(42L);
        assertThat(EtagSupport.parseIfMatch("  \"7\"  ")).isEqualTo(7L);
        EtagSupport.assertMatches("\"5\"", 5L);
    }

    @Test
    void rejectsMissingHeaderWith428() {
        assertThatThrownBy(() -> EtagSupport.parseIfMatch(null))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.errorCode()).isEqualTo(ErrorCode.PRECONDITION_REQUIRED));
        assertThatThrownBy(() -> EtagSupport.parseIfMatch("   "))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.errorCode()).isEqualTo(ErrorCode.PRECONDITION_REQUIRED));
    }

    @Test
    void rejectsMalformedOrWeakEtagWith400() {
        assertThatThrownBy(() -> EtagSupport.parseIfMatch("5"))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.errorCode()).isEqualTo(ErrorCode.INVALID_PARAMETER));
        assertThatThrownBy(() -> EtagSupport.parseIfMatch("W/\"5\""))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.errorCode()).isEqualTo(ErrorCode.INVALID_PARAMETER));
    }

    @Test
    void rejectsStaleVersionWith412() {
        assertThatThrownBy(() -> EtagSupport.assertMatches("\"3\"", 4L))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.errorCode()).isEqualTo(ErrorCode.PRECONDITION_FAILED));
    }
}
