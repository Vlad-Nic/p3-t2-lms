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

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EnrollmentHttpClientTest {

    private static final String BASE_URL = "http://enrollment-service";

    @Mock
    private RestTemplate restTemplate;

    private EnrollmentHttpClient client;

    private UUID learnerId;
    private UUID courseId;

    @BeforeEach
    void setUp() {
        client = new EnrollmentHttpClient(restTemplate, BASE_URL);
        learnerId = UUID.randomUUID();
        courseId = UUID.randomUUID();
    }

    // --------------------------------------------------
    // synchronizeCompletion
    // --------------------------------------------------

    @Test
    void synchronizeCompletion_shouldBeNoOp() {
        client.synchronizeCompletion(learnerId, courseId);

        verifyNoInteractions(restTemplate);
    }

    // --------------------------------------------------
    // isEnrolled
    // --------------------------------------------------

    @Test
    void isEnrolled_shouldReturnTrueWhenEnrolledIsTrue() {
        when(restTemplate.exchange(any(String.class), eq(HttpMethod.GET),
                any(HttpEntity.class), eq(Map.class), eq(courseId)))
                .thenReturn(ResponseEntity.ok(Map.of("enrolled", Boolean.TRUE)));

        boolean result = client.isEnrolled(courseId, "token-value");

        assertTrue(result);
    }

    @Test
    void isEnrolled_shouldReturnFalseWhenEnrolledIsFalse() {
        when(restTemplate.exchange(any(String.class), eq(HttpMethod.GET),
                any(HttpEntity.class), eq(Map.class), eq(courseId)))
                .thenReturn(ResponseEntity.ok(Map.of("enrolled", Boolean.FALSE)));

        boolean result = client.isEnrolled(courseId, "token-value");

        assertFalse(result);
    }

    @Test
    void isEnrolled_shouldReturnFalseWhenEnrolledKeyMissing() {
        when(restTemplate.exchange(any(String.class), eq(HttpMethod.GET),
                any(HttpEntity.class), eq(Map.class), eq(courseId)))
                .thenReturn(ResponseEntity.ok(Map.of("otherKey", Boolean.TRUE)));

        boolean result = client.isEnrolled(courseId, "token-value");

        assertFalse(result);
    }

    @Test
    void isEnrolled_shouldReturnFalseWhenEnrolledValueIsNull() {
        java.util.Map<String, Object> body = new java.util.HashMap<>();
        body.put("enrolled", null);

        when(restTemplate.exchange(any(String.class), eq(HttpMethod.GET),
                any(HttpEntity.class), eq(Map.class), eq(courseId)))
                .thenReturn(ResponseEntity.ok(body));

        boolean result = client.isEnrolled(courseId, "token-value");

        assertFalse(result);
    }

    @Test
    void isEnrolled_shouldReturnFalseWhenEnrolledValueIsNotBoolean() {
        when(restTemplate.exchange(any(String.class), eq(HttpMethod.GET),
                any(HttpEntity.class), eq(Map.class), eq(courseId)))
                .thenReturn(ResponseEntity.ok(Map.of("enrolled", "true")));

        boolean result = client.isEnrolled(courseId, "token-value");

        assertFalse(result);
    }

    @Test
    void isEnrolled_shouldReturnFalseWhenBodyIsNull() {
        when(restTemplate.exchange(any(String.class), eq(HttpMethod.GET),
                any(HttpEntity.class), eq(Map.class), eq(courseId)))
                .thenReturn(ResponseEntity.ok(null));

        boolean result = client.isEnrolled(courseId, "token-value");

        assertFalse(result);
    }

    @Test
    void isEnrolled_shouldSendBearerHeader() {
        when(restTemplate.exchange(any(String.class), eq(HttpMethod.GET),
                any(HttpEntity.class), eq(Map.class), eq(courseId)))
                .thenReturn(ResponseEntity.ok(Map.of("enrolled", Boolean.TRUE)));

        client.isEnrolled(courseId, "token-value");

        ArgumentCaptor<HttpEntity<Void>> entityCaptor = ArgumentCaptor.forClass(HttpEntity.class);
        verify(restTemplate).exchange(any(String.class), eq(HttpMethod.GET),
                entityCaptor.capture(), eq(Map.class), eq(courseId));

        HttpHeaders headers = entityCaptor.getValue().getHeaders();
        String auth = headers.getFirst(HttpHeaders.AUTHORIZATION);
        assertEquals("Bearer token-value", auth);
    }

    @Test
    void isEnrolled_shouldSendBearerHeaderWhenTokenAlreadyHasPrefix() {
        when(restTemplate.exchange(any(String.class), eq(HttpMethod.GET),
                any(HttpEntity.class), eq(Map.class), eq(courseId)))
                .thenReturn(ResponseEntity.ok(Map.of("enrolled", Boolean.TRUE)));

        client.isEnrolled(courseId, "Bearer token-value");

        ArgumentCaptor<HttpEntity<Void>> entityCaptor = ArgumentCaptor.forClass(HttpEntity.class);
        verify(restTemplate).exchange(any(String.class), eq(HttpMethod.GET),
                entityCaptor.capture(), eq(Map.class), eq(courseId));

        String auth = entityCaptor.getValue().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        // No stripping anymore: setBearerAuth("Bearer token-value") -> "Bearer Bearer token-value"
        assertEquals("Bearer Bearer token-value", auth);
    }

    @Test
    void isEnrolled_shouldCallCorrectUrlAndPassCourseIdAsPathVariable() {
        when(restTemplate.exchange(any(String.class), eq(HttpMethod.GET),
                any(HttpEntity.class), eq(Map.class), eq(courseId)))
                .thenReturn(ResponseEntity.ok(Map.of("enrolled", Boolean.TRUE)));

        client.isEnrolled(courseId, "token-value");

        String expectedUrl = BASE_URL + "/api/v1/courses/{courseId}/enrollments/me";

        verify(restTemplate).exchange(
                eq(expectedUrl),
                eq(HttpMethod.GET),
                any(HttpEntity.class),
                eq(Map.class),
                eq(courseId)
        );
    }
}