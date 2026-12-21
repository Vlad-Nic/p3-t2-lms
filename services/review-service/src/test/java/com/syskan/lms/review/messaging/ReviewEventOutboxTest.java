package com.syskan.lms.review.messaging;

import static org.assertj.core.api.Assertions.assertThat;

import com.syskan.lms.review.common.RequestIdFilter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

class ReviewEventOutboxTest {

    @AfterEach
    void clear() {
        MDC.clear();
    }

    @Test
    void usesTheTraceIdWhenTracing() {
        MDC.put("traceId", "4bf92f3577b34da6a3ce929d0e0e4736");
        MDC.put(RequestIdFilter.MDC_KEY, "req-1");

        assertThat(ReviewEventOutbox.traceId()).isEqualTo("4bf92f3577b34da6a3ce929d0e0e4736");
    }

    @Test
    void fallsBackToTheRequestId() {
        MDC.put(RequestIdFilter.MDC_KEY, "req-2");

        assertThat(ReviewEventOutbox.traceId()).isEqualTo("req-2");
    }

    @Test
    void isNullOutsideARequest() {
        assertThat(ReviewEventOutbox.traceId()).isNull();
    }
}
