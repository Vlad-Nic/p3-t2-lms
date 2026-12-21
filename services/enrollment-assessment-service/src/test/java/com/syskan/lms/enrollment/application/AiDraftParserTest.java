package com.syskan.lms.enrollment.application;

import com.syskan.lms.enrollment.common.ApiException;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class AiDraftParserTest {
    static final String GOOD = """
            [{"prompt":"What runs Java bytecode?","options":["JVM","HTML","CSS","SQL"],"correctIndex":0}]
            """;
    private final AiDraftParser parser = new AiDraftParser();

    @Test
    void strictValidQuestion() {
        var result = parser.parse(GOOD, 1).getFirst();
        assertThat(result.prompt()).isEqualTo("What runs Java bytecode?");
        assertThat(result.options()).containsExactly("JVM", "HTML", "CSS", "SQL");
        assertThat(result.correctIndex()).isZero();
    }

    @Test
    void rejectsMalformedDuplicateAndOutOfRangeOutput() {
        for (String bad : new String[]{null, "x".repeat(24001), "{", "null", "{}", "[]", GOOD + "{}",
                "[null]", GOOD.replace("\"correctIndex\":0", "\"correctIndex\":0,\"correctIndex\":1"),
                GOOD.replace("\"correctIndex\":0", "\"correctIndex\":4"),
                GOOD.replace("\"correctIndex\":0", "\"correctIndex\":0.5"),
                GOOD.replace("\"correctIndex\":0", "\"correctIndex\":\"0\""),
                GOOD.replace("\"correctIndex\":0", "\"correctIndex\":0,\"other\":1"),
                GOOD.replace("\"JVM\"", "null"), GOOD.replace("\"SQL\"", "\"jvm\""),
                GOOD.replace("\"SQL\"", "\" \""), GOOD.replace(",\"SQL\"", ""),
                GOOD.replace("\"options\":[\"JVM\",\"HTML\",\"CSS\",\"SQL\"]", "\"options\":{}"),
                GOOD.replace("What runs Java bytecode?", " "), GOOD.replace("What runs Java bytecode?", "x".repeat(501)),
                GOOD.replace("JVM", "x".repeat(251))}) {
            assertThatThrownBy(() -> parser.parse(bad, 1)).isInstanceOfSatisfying(ApiException.class,
                    ex -> assertThat(ex.getCode()).isEqualTo("AI_UNAVAILABLE"));
        }
        assertThatThrownBy(() -> parser.parse(GOOD, 2)).isInstanceOf(ApiException.class);
        String duplicate = "[" + GOOD.strip().substring(1,GOOD.strip().length()-1) + "," +
                GOOD.strip().substring(1,GOOD.strip().length()-1) + "]";
        assertThatThrownBy(() -> parser.parse(duplicate, 2)).isInstanceOf(ApiException.class);
    }
}
