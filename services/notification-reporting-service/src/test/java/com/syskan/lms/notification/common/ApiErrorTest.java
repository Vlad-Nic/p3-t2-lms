package com.syskan.lms.notification.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class ApiErrorTest {

    @Test
    void holdsTheDesignDocErrorFields() {
        ApiError.FieldError field = new ApiError.FieldError("page", "must be zero or more");
        ApiError error = new ApiError(Instant.EPOCH, 400, "INVALID_PARAMETER", "Bad page", "/api/v1/notifications",
                "trace-1", List.of(field));

        assertThat(error.status()).isEqualTo(400);
        assertThat(error.code()).isEqualTo("INVALID_PARAMETER");
        assertThat(error.traceId()).isEqualTo("trace-1");
        assertThat(error.fieldErrors()).singleElement().satisfies(f -> {
            assertThat(f.field()).isEqualTo("page");
            assertThat(f.message()).isEqualTo("must be zero or more");
        });
    }
}
