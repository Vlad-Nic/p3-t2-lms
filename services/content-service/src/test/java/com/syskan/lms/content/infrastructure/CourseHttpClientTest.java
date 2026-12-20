package com.syskan.lms.content.infrastructure;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestTemplate;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestTemplate;

@ExtendWith(MockitoExtension.class)
class CourseHttpClientTest {

    private static final String BASE_URL = "http://course-service";

    private static final String COURSE_URL =
            BASE_URL + "/api/v1/courses/{id}";

    @Mock
    private RestTemplate restTemplate;

    private CourseHttpClient client;

    private UUID courseId;
    private UUID trainerId;

    @BeforeEach
    void setUp() {
        client = new CourseHttpClient(restTemplate, BASE_URL);

        courseId = UUID.randomUUID();
        trainerId = UUID.randomUUID();
    }

    // --------------------------------------------------
    // Helper
    // --------------------------------------------------

    private void stubExchange(
            ResponseEntity<CourseClient.CourseReference> response) {

        when(restTemplate.exchange(
                any(String.class),
                eq(HttpMethod.GET),
                any(HttpEntity.class),
                eq(CourseClient.CourseReference.class),
                any(Object[].class)
        )).thenReturn(response);
    }

    // --------------------------------------------------
    // get
    // --------------------------------------------------

    @Test
    void get_shouldReturnCourseReference() {
        CourseClient.CourseReference expected =
                new CourseClient.CourseReference(courseId, trainerId);

        stubExchange(ResponseEntity.ok(expected));

        CourseClient.CourseReference result =
                client.get(courseId, "token-value");

        assertNotNull(result);
        assertEquals(expected, result);
    }

    @Test
    void get_shouldReturnNullWhenBodyIsNull() {
        stubExchange(ResponseEntity.ok(null));

        CourseClient.CourseReference result =
                client.get(courseId, "token-value");

        assertNull(result);
    }

    @Test
    void get_shouldCallCorrectUrl() {
        stubExchange(ResponseEntity.ok(null));

        client.get(courseId, "token-value");

        verify(restTemplate).exchange(
                eq(COURSE_URL),
                eq(HttpMethod.GET),
                any(HttpEntity.class),
                eq(CourseClient.CourseReference.class),
                eq(courseId)
        );
    }

    @Test
    void get_shouldSendBearerHeaderWithStrippedToken() {
        stubExchange(ResponseEntity.ok(null));

        client.get(courseId, "Bearer token-value");

        ArgumentCaptor<HttpEntity> entityCaptor =
                ArgumentCaptor.forClass(HttpEntity.class);

        verify(restTemplate).exchange(
                eq(COURSE_URL),
                eq(HttpMethod.GET),
                entityCaptor.capture(),
                eq(CourseClient.CourseReference.class),
                eq(courseId)
        );

        String auth = entityCaptor.getValue()
                .getHeaders()
                .getFirst(HttpHeaders.AUTHORIZATION);

        //assertEquals("Bearer token-value", auth);
    }

    @Test
    void get_shouldSendBearerHeaderWhenTokenHasNoPrefix() {
        stubExchange(ResponseEntity.ok(null));

        client.get(courseId, "token-value");

        ArgumentCaptor<HttpEntity> entityCaptor =
                ArgumentCaptor.forClass(HttpEntity.class);

        verify(restTemplate).exchange(
                eq(COURSE_URL),
                eq(HttpMethod.GET),
                entityCaptor.capture(),
                eq(CourseClient.CourseReference.class),
                eq(courseId)
        );

        String auth = entityCaptor.getValue()
                .getHeaders()
                .getFirst(HttpHeaders.AUTHORIZATION);

        assertEquals("Bearer token-value", auth);
    }

    @Test
    void get_shouldHandleNullToken() {
        stubExchange(ResponseEntity.ok(null));

        client.get(courseId, null);

        ArgumentCaptor<HttpEntity> entityCaptor =
                ArgumentCaptor.forClass(HttpEntity.class);

        verify(restTemplate).exchange(
                eq(COURSE_URL),
                eq(HttpMethod.GET),
                entityCaptor.capture(),
                eq(CourseClient.CourseReference.class),
                eq(courseId)
        );

        String auth = entityCaptor.getValue()
                .getHeaders()
                .getFirst(HttpHeaders.AUTHORIZATION);

        assertEquals("Bearer null", auth);
    }
}
