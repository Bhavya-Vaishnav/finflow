package com.finflow.identity.organization.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.finflow.identity.shared.exception.ApiException;
import com.finflow.identity.shared.exception.ErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class OrganizationValidatorTest {

    @Test
    void acceptsValidPanGstinAndStateCodeAndNormalizesCase() {
        String state = OrganizationValidator.normalizeRequiredCode(" 24 ");
        String pan = OrganizationValidator.validatePan("abcde1234f");
        String gstin = OrganizationValidator.validateOrganizationGstin("24abcde1234f1z5", state, pan);

        assertThat(state).isEqualTo("24");
        assertThat(pan).isEqualTo("ABCDE1234F");
        assertThat(gstin).isEqualTo("24ABCDE1234F1Z5");
        assertThat(OrganizationValidator.validatePan("  ")).isNull();
        assertThat(OrganizationValidator.validateOrganizationGstin(null, state, pan)).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "123456789012345",
            "00ABCDE1234F1Z5",
            "98ABCDE1234F1Z5",
            "24ABCDE1234F0Z5",
            "24ABCDE1234F1A5",
            "24123451234F1Z5",
            "24ABCDE1234F1Z",
            "24ABCDE1234F1Z55"
    })
    void rejectsMalformedGstinWith422(String gstin) {
        assertThatThrownBy(() -> OrganizationValidator.validateOrganizationGstin(gstin, null, null))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.errorCode()).isEqualTo(ErrorCode.INVALID_GSTIN));
    }

    @Test
    void rejectsGstinMismatchedWithStateCodeOrPan() {
        assertThatThrownBy(() -> OrganizationValidator.validateOrganizationGstin("27ABCDE1234F1Z5", "24", null))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.errorCode()).isEqualTo(ErrorCode.INVALID_GSTIN));
        assertThatThrownBy(() -> OrganizationValidator.validateOrganizationGstin("24ZZZZZ9999Z1Z5", "24", "ABCDE1234F"))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.errorCode()).isEqualTo(ErrorCode.INVALID_GSTIN));
    }

    @ParameterizedTest
    @ValueSource(strings = {"00", "39", "98", "XX", "2"})
    void rejectsInvalidStateCodeWith422(String stateCode) {
        assertThatThrownBy(() -> OrganizationValidator.normalizeRequiredCode(stateCode))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.errorCode()).isEqualTo(ErrorCode.INVALID_STATE_CODE));
    }

    @ParameterizedTest
    @ValueSource(strings = {"ABCD1234F", "1234567890", "ABCDE12345"})
    void rejectsInvalidPanWith422(String pan) {
        assertThatThrownBy(() -> OrganizationValidator.validatePan(pan))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.errorCode()).isEqualTo(ErrorCode.INVALID_PAN));
    }
}
