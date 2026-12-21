package com.syskan.lms.notification.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.servlet.FilterChain;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class RequestIdFilterTest {

    private final RequestIdFilter filter = new RequestIdFilter();

    @Test
    void reusesTheGatewaysRequestId() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Request-Id", "req-123_abc.DEF");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> seen = new AtomicReference<>();

        filter.doFilter(request, response, (req, res) -> seen.set(MDC.get("requestId")));

        assertThat(seen.get()).isEqualTo("req-123_abc.DEF");
        assertThat(response.getHeader("X-Request-Id")).isEqualTo("req-123_abc.DEF");
        assertThat(MDC.get("requestId")).isNull();
    }

    @Test
    void createsARequestIdWhenNoneIsSent() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> seen = new AtomicReference<>();

        filter.doFilter(new MockHttpServletRequest(), response, (req, res) -> seen.set(MDC.get("requestId")));

        assertThat(UUID.fromString(seen.get())).isNotNull();
        assertThat(response.getHeader("X-Request-Id")).isEqualTo(seen.get());
    }

    @Test
    void replacesUnsafeOrOversizedIds() {
        assertThat(RequestIdFilter.resolve("bad\nINFO fake log line")).isNotEqualTo("bad\nINFO fake log line");
        assertThat(RequestIdFilter.resolve("a".repeat(65))).hasSize(36);
        assertThat(RequestIdFilter.resolve("")).hasSize(36);
        assertThat(RequestIdFilter.resolve("a".repeat(64))).isEqualTo("a".repeat(64));
    }

    @Test
    void clearsTheRequestIdEvenWhenTheRequestFails() {
        FilterChain failing = (req, res) -> {
            throw new IllegalStateException("boom");
        };

        assertThatThrownBy(() -> filter.doFilter(new MockHttpServletRequest(), new MockHttpServletResponse(), failing))
                .isInstanceOf(IllegalStateException.class);
        assertThat(MDC.get("requestId")).isNull();
    }
}
