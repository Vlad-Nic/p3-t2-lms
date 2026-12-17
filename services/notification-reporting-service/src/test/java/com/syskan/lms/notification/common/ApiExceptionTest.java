package com.syskan.lms.notification.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class ApiExceptionTest {

    @Test
    void carriesStatusCodeAndMessage() {
        ApiException e = new ApiException(HttpStatus.CONFLICT, "REVIEW_DUPLICATE", "Already reviewed");

        assertThat(e.getStatus()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(e.getCode()).isEqualTo("REVIEW_DUPLICATE");
        assertThat(e.getMessage()).isEqualTo("Already reviewed");
    }

    @Test
    void statusAndCodeAreRequired() {
        assertThatThrownBy(() -> new ApiException(null, "X", "m")).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ApiException(HttpStatus.CONFLICT, null, "m")).isInstanceOf(NullPointerException.class);
    }
}
