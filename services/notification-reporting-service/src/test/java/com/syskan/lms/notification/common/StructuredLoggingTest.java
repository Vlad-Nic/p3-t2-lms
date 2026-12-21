package com.syskan.lms.notification.common;

import static org.assertj.core.api.Assertions.assertThat;

import com.syskan.lms.notification.support.MySqlTestBase;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@ExtendWith(OutputCaptureExtension.class)
class StructuredLoggingTest extends MySqlTestBase {

    @Test
    void logLinesAreEcsJsonWithServiceEnvLoggerAndRequestId(CapturedOutput output) {
        MDC.put(RequestIdFilter.MDC_KEY, "req-structured-1");
        try {
            LoggerFactory.getLogger("AUDIT").info("structured logging probe");
        } finally {
            MDC.remove(RequestIdFilter.MDC_KEY);
        }

        String line = Arrays.stream(output.getOut().split("\\R"))
                .filter(l -> l.contains("structured logging probe"))
                .findFirst()
                .orElseThrow();
        JsonNode json = JsonMapper.builder().build().readTree(line);

        assertThat(field(json, "service", "name")).isEqualTo("notification-reporting-service");
        assertThat(field(json, "service", "environment")).isEqualTo("local");
        assertThat(field(json, "log", "logger")).isEqualTo("AUDIT");
        assertThat(field(json, "log", "level")).isEqualTo("INFO");
        assertThat(json.path("requestId").asString()).isEqualTo("req-structured-1");
        assertThat(json.path("message").asString()).isEqualTo("structured logging probe");
    }

    private static String field(JsonNode json, String parent, String child) {
        JsonNode nested = json.path(parent).path(child);
        return nested.isMissingNode() ? json.path(parent + "." + child).asString() : nested.asString();
    }
}
