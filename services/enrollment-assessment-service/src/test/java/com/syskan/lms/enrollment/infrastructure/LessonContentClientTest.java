package com.syskan.lms.enrollment.infrastructure;

import com.syskan.lms.enrollment.common.ApiException;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class LessonContentClientTest {
    private final UUID lesson = UUID.randomUUID(), course = UUID.randomUUID();
    private MockRestServiceServer server;
    private LessonContentClient client;
    private final String path = "http://content.test/api/v1/internal/lessons/" + lesson + "/content";
    @BeforeEach void setup() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://content.test");
        server = MockRestServiceServer.bindTo(builder).build();
        client = new LessonContentClient(builder.build());
    }
    @Test void verifiesResponseAndForwardsToken() {
        server.expect(requestTo(path)).andExpect(header("Authorization","Bearer token")).andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"lessonId":"%s","courseId":"%s","bodyText":"java","title":"ignored"}
                        """.formatted(lesson, course), MediaType.APPLICATION_JSON));
        assertThat(client.get(lesson,"token").courseId()).isEqualTo(course);
        server.verify();
    }
    @Test void errorsFailClosed() {
        for (HttpStatus status : new HttpStatus[]{HttpStatus.NOT_FOUND,HttpStatus.FORBIDDEN,HttpStatus.INTERNAL_SERVER_ERROR}) {
            server.reset();
            server.expect(requestTo(path)).andRespond(withStatus(status));
            assertThatThrownBy(() -> client.get(lesson,"token")).isInstanceOfSatisfying(ApiException.class,
                    ex -> assertThat(ex.getStatus()).isEqualTo(status == HttpStatus.INTERNAL_SERVER_ERROR
                            ? HttpStatus.SERVICE_UNAVAILABLE : status));
            server.verify();
        }
        for (String body : new String[]{"", "{", "{}", """
                {"lessonId":"%s","bodyText":"java"}
                """.formatted(lesson), """
                {"lessonId":"%s","courseId":"%s"}
                """.formatted(UUID.randomUUID(),course)}) {
            server.reset();
            server.expect(requestTo(path)).andRespond(withSuccess(body,MediaType.APPLICATION_JSON));
            assertThatThrownBy(() -> client.get(lesson,"token")).isInstanceOfSatisfying(ApiException.class,
                    ex -> assertThat(ex.getCode()).isEqualTo("AI_UNAVAILABLE"));
            server.verify();
        }
    }
}
