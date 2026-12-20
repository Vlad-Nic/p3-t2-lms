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

@ExtendWith(MockitoExtension.class)
class CourseHttpClientTest {

    private static final String BASE_URL = "http://course-service";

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

    @Test
    void get_shouldReturnCourseReference() {
        CourseClient.CourseReference expected =
                new CourseClient.CourseReference(courseId, trainerId);

        when(restTemplate.exchange(any(String.class), eq(HttpMethod.GET),
                any(HttpEntity.class), eq(CourseClient.CourseReference.class)))
                .thenReturn(ResponseEntity.ok(expected));

        CourseClient.CourseReference result = client.get(courseId, "Bearer token-value");

        assertNotNull(result);
        assertEquals(expected, result);
    }

    @Test
    void get_shouldReturnNullWhenBodyIsNull() {
        when(restTemplate.exchange(any(String.class), eq(HttpMethod.GET),
                any(HttpEntity.class), eq(CourseClient.CourseReference.class)))
                .thenReturn(ResponseEntity.ok(null));

        CourseClient.CourseReference result = client.get(courseId, "Bearer token-value");

        assertNull(result);
    }

    @Test
    void get_shouldCallCorrectUrl() {
        when(restTemplate.exchange(any(String.class), eq(HttpMethod.GET),
                any(HttpEntity.class), eq(CourseClient.CourseReference.class)))
                .thenReturn(ResponseEntity.ok(null));

        client.get(courseId, "Bearer token-value");

        String expectedUrl = BASE_URL + "/internal/courses/" + courseId;

        verify(restTemplate).exchange(eq(expectedUrl), eq(HttpMethod.GET),
                any(HttpEntity.class), eq(CourseClient.CourseReference.class));
    }

    @Test
    void get_shouldSendBearerHeaderWithStrippedToken() {
        when(restTemplate.exchange(any(String.class), eq(HttpMethod.GET),
                any(HttpEntity.class), eq(CourseClient.CourseReference.class)))
                .thenReturn(ResponseEntity.ok(null));

        client.get(courseId, "Bearer token-value");

        ArgumentCaptor<HttpEntity<Void>> entityCaptor = ArgumentCaptor.forClass(HttpEntity.class);
        verify(restTemplate).exchange(any(String.class), eq(HttpMethod.GET),
                entityCaptor.capture(), eq(CourseClient.CourseReference.class));

        String auth = entityCaptor.getValue().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        assertEquals("Bearer token-value", auth);
    }

    @Test
    void get_shouldSendBearerHeaderWhenTokenHasNoPrefix() {
        when(restTemplate.exchange(any(String.class), eq(HttpMethod.GET),
                any(HttpEntity.class), eq(CourseClient.CourseReference.class)))
                .thenReturn(ResponseEntity.ok(null));

        client.get(courseId, "token-value");

        ArgumentCaptor<HttpEntity<Void>> entityCaptor = ArgumentCaptor.forClass(HttpEntity.class);
        verify(restTemplate).exchange(any(String.class), eq(HttpMethod.GET),
                entityCaptor.capture(), eq(CourseClient.CourseReference.class));

        String auth = entityCaptor.getValue().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        assertEquals("Bearer token-value", auth);
    }

    @Test
    void get_shouldSendBearerHeaderWhenTokenIsNull() {
        when(restTemplate.exchange(any(String.class), eq(HttpMethod.GET),
                any(HttpEntity.class), eq(CourseClient.CourseReference.class)))
                .thenReturn(ResponseEntity.ok(null));

        client.get(courseId, null);

        ArgumentCaptor<HttpEntity<Void>> entityCaptor = ArgumentCaptor.forClass(HttpEntity.class);
        verify(restTemplate).exchange(any(String.class), eq(HttpMethod.GET),
                entityCaptor.capture(), eq(CourseClient.CourseReference.class));

        String auth = entityCaptor.getValue().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        assertEquals("Bearer null", auth);
    }
}