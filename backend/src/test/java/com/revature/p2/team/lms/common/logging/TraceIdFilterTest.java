package com.revature.p2.team.lms.common.logging;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class TraceIdFilterTest {

    private final TraceIdFilter filter = new TraceIdFilter();

    private String run(String incoming, AtomicReference<String> seenInMdc) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        if (incoming != null) {
            request.addHeader(TraceIdFilter.HEADER, incoming);
        }
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, (req, res) -> seenInMdc.set(MDC.get(TraceIdFilter.MDC_KEY)));
        return response.getHeader(TraceIdFilter.HEADER);
    }

    @Test
    void generatesIdWhenNoneSent() throws Exception {
        AtomicReference<String> mdc = new AtomicReference<>();
        String header = run(null, mdc);

        assertThat(header).matches("[a-f0-9]{32}");
        assertThat(mdc.get()).isEqualTo(header);
        assertThat(MDC.get(TraceIdFilter.MDC_KEY)).as("MDC cleaned after request").isNull();
    }

    @Test
    void reusesSafeIncomingId() throws Exception {
        assertThat(run("frontend-req-12345", new AtomicReference<>())).isEqualTo("frontend-req-12345");
    }

    @Test
    void replacesUnsafeIncomingId() throws Exception {
        String header = run("bad id\r\ninjected", new AtomicReference<>());
        assertThat(header).matches("[a-f0-9]{32}");
    }
}
