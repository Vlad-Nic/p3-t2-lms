package com.syskan.lms.notification.common;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;

class GlobalExceptionHandlerTraceIdTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    @Test
    void errorBodyCarriesTheTraceIdWhenTracingIsActive() {
        MDC.put("traceId", "4bf92f3577b34da6a3ce929d0e0e4736");
        MDC.put(RequestIdFilter.MDC_KEY, "req-1");

        ApiError body = handler.handleApi(new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "missing"),
                new MockHttpServletRequest("GET", "/api/v1/x")).getBody();

        assertThat(body.traceId()).isEqualTo("4bf92f3577b34da6a3ce929d0e0e4736");
    }

    @Test
    void fallsBackToTheRequestIdWithoutTracing() {
        MDC.put(RequestIdFilter.MDC_KEY, "req-2");

        assertThat(GlobalExceptionHandler.traceId()).isEqualTo("req-2");
    }

    @Test
    void isNullOutsideARequest() {
        assertThat(GlobalExceptionHandler.traceId()).isNull();
    }
}
