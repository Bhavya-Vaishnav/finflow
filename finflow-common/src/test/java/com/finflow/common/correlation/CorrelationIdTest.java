package com.finflow.common.correlation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class CorrelationIdTest {

    @ParameterizedTest
    @ValueSource(strings = {"a", "abc-123_XYZ", "0123456789012345678901234567890123456789012345678901234567890123"})
    void keepsValidInboundValue(String inbound) {
        assertThat(CorrelationId.resolve(inbound)).isEqualTo(inbound);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"has space", "line\nbreak", "semi;colon",
            "01234567890123456789012345678901234567890123456789012345678901234"})
    void replacesInvalidInboundValue(String inbound) {
        assertThat(CorrelationId.resolve(inbound)).isNotEqualTo(inbound).satisfies(UUID::fromString);
    }

    @Test
    void generatesDistinctValues() {
        assertThat(CorrelationId.resolve(null)).isNotEqualTo(CorrelationId.resolve(null));
    }
}
