package com.finflow.identity.shared.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import com.finflow.identity.shared.exception.ApiException;
import com.finflow.identity.shared.exception.ErrorCode;
import org.junit.jupiter.api.Test;

class PageRequestTest {

    @Test
    void appliesDefaultsAndComputesOffset() {
        PageRequest request = PageRequest.of(null, null);
        assertThat(request.page()).isZero();
        assertThat(request.size()).isEqualTo(25);
        assertThat(request.offset()).isZero();

        PageRequest second = PageRequest.of(2, 100);
        assertThat(second.offset()).isEqualTo(200);

        PageResponse<String> response = PageResponse.of(List.of("a"), PageRequest.of(0, 10), 21);
        assertThat(response.totalPages()).isEqualTo(3);
    }

    @Test
    void rejectsOutOfBoundsValuesWith400() {
        assertThatThrownBy(() -> PageRequest.of(-1, 10))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.errorCode()).isEqualTo(ErrorCode.INVALID_PARAMETER));
        assertThatThrownBy(() -> PageRequest.of(0, 0))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.errorCode()).isEqualTo(ErrorCode.INVALID_PARAMETER));
        assertThatThrownBy(() -> PageRequest.of(0, 101))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.errorCode()).isEqualTo(ErrorCode.INVALID_PARAMETER));
    }
}
