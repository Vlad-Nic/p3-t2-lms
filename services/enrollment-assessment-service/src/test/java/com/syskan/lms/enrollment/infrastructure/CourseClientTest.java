package com.syskan.lms.enrollment.infrastructure;

import com.syskan.lms.enrollment.common.ApiException;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.http.*;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.*;

import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class CourseClientTest {
    private final UUID course = UUID.randomUUID(), trainer = UUID.randomUUID();
    private MockRestServiceServer server;
    private CourseClient client;
    private final String path = "/api/v1/courses/{id}";

    @BeforeEach
    void setup() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://course.test");
        server = MockRestServiceServer.bindTo(builder).build();
        client = new CourseClient(builder.build(), path);
    }

    @Test
    void forwardsBearerAndReadsOwner() {
        server.expect(requestTo("http://course.test/api/v1/courses/" + course))
                .andExpect(method(HttpMethod.GET)).andExpect(header("Authorization", "Bearer token"))
                .andRespond(withSuccess("""
                        {"id":"%s","trainerId":"%s","title":"Ignored title"}
                        """.formatted(course, trainer), MediaType.APPLICATION_JSON));
        assertThat(client.get(course, "token").trainerId()).isEqualTo(trainer);
        server.verify();
    }

    @Test
    void mapsMissingForbiddenAndUnavailableCourse() {
        error(HttpStatus.NOT_FOUND, HttpStatus.NOT_FOUND);
        error(HttpStatus.FORBIDDEN, HttpStatus.FORBIDDEN);
        error(HttpStatus.INTERNAL_SERVER_ERROR, HttpStatus.SERVICE_UNAVAILABLE);
    }

    @Test
    void malformedMissingOrMismatchedResponseFailsClosed() {
        invalidBody("");
        invalidBody("{");
        invalidBody("{\"id\":\"" + UUID.randomUUID() + "\",\"trainerId\":\"" + trainer + "\"}");
    }

    private void error(HttpStatus upstream, HttpStatus expected) {
        server.reset();
        server.expect(requestTo("http://course.test/api/v1/courses/" + course)).andRespond(withStatus(upstream));
        assertThatThrownBy(() -> client.get(course, "token")).isInstanceOfSatisfying(ApiException.class,
                ex -> assertThat(ex.getStatus()).isEqualTo(expected));
        server.verify();
    }

    private void invalidBody(String body) {
        server.reset();
        server.expect(requestTo("http://course.test/api/v1/courses/" + course))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> client.get(course, "token")).isInstanceOfSatisfying(ApiException.class,
                ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
        server.verify();
    }
}
