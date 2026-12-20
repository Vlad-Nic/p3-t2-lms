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

import java.net.URI;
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
    void synchronizeCompletion_shouldPostToCorrectUrl() {
        client.synchronizeCompletion(learnerId, courseId);

        String expectedUrl = BASE_URL + "/internal/enrollments/" + learnerId
                + "/courses/" + courseId + "/completion-sync";

        verify(restTemplate).postForLocation(expectedUrl, null);
    }

    // --------------------------------------------------
    // isEnrolled
    // --------------------------------------------------

    @Test
    void isEnrolled_shouldReturnTrueWhenBodyIsTrue() {
        when(restTemplate.exchange(any(String.class), eq(HttpMethod.GET), any(HttpEntity.class),
                eq(Boolean.class))).thenReturn(ResponseEntity.ok(Boolean.TRUE));

        boolean result = client.isEnrolled(learnerId, courseId, "Bearer token-value");

        assertTrue(result);
    }

    @Test
    void isEnrolled_shouldReturnFalseWhenBodyIsFalse() {
        when(restTemplate.exchange(any(String.class), eq(HttpMethod.GET), any(HttpEntity.class),
                eq(Boolean.class))).thenReturn(ResponseEntity.ok(Boolean.FALSE));

        boolean result = client.isEnrolled(learnerId, courseId, "Bearer token-value");

        assertFalse(result);
    }

    @Test
    void isEnrolled_shouldReturnFalseWhenBodyIsNull() {
        when(restTemplate.exchange(any(String.class), eq(HttpMethod.GET), any(HttpEntity.class),
                eq(Boolean.class))).thenReturn(ResponseEntity.ok(null));

        boolean result = client.isEnrolled(learnerId, courseId, "Bearer token-value");

        assertFalse(result);
    }

    @Test
    void isEnrolled_shouldSendBearerHeaderWithStrippedToken() {
        when(restTemplate.exchange(any(String.class), eq(HttpMethod.GET), any(HttpEntity.class),
                eq(Boolean.class))).thenReturn(ResponseEntity.ok(Boolean.TRUE));

        client.isEnrolled(learnerId, courseId, "Bearer token-value");

        ArgumentCaptor<HttpEntity<Void>> entityCaptor = ArgumentCaptor.forClass(HttpEntity.class);
        verify(restTemplate).exchange(any(String.class), eq(HttpMethod.GET),
                entityCaptor.capture(), eq(Boolean.class));

        HttpHeaders headers = entityCaptor.getValue().getHeaders();
        String auth = headers.getFirst(HttpHeaders.AUTHORIZATION);
        assertEquals("Bearer token-value", auth);
    }

    @Test
    void isEnrolled_shouldSendBearerHeaderWhenTokenHasNoPrefix() {
        when(restTemplate.exchange(any(String.class), eq(HttpMethod.GET), any(HttpEntity.class),
                eq(Boolean.class))).thenReturn(ResponseEntity.ok(Boolean.TRUE));

        client.isEnrolled(learnerId, courseId, "token-value");

        ArgumentCaptor<HttpEntity<Void>> entityCaptor = ArgumentCaptor.forClass(HttpEntity.class);
        verify(restTemplate).exchange(any(String.class), eq(HttpMethod.GET),
                entityCaptor.capture(), eq(Boolean.class));

        String auth = entityCaptor.getValue().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        assertEquals("Bearer token-value", auth);
    }

    @Test
    void isEnrolled_shouldSendBearerHeaderWhenTokenIsNull() {
        when(restTemplate.exchange(any(String.class), eq(HttpMethod.GET), any(HttpEntity.class),
                eq(Boolean.class))).thenReturn(ResponseEntity.ok(Boolean.TRUE));

        client.isEnrolled(learnerId, courseId, null);

        ArgumentCaptor<HttpEntity<Void>> entityCaptor = ArgumentCaptor.forClass(HttpEntity.class);
        verify(restTemplate).exchange(any(String.class), eq(HttpMethod.GET),
                entityCaptor.capture(), eq(Boolean.class));

        // setBearerAuth(null) would throw; but stripBearerPrefix(null) returns null,
        // so setBearerAuth(null) is called — verify behavior
        String auth = entityCaptor.getValue().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        // Spring's setBearerAuth(null) produces "Bearer null"
        assertEquals("Bearer null", auth);
    }

    @Test
    void isEnrolled_shouldCallCorrectUrl() {
        when(restTemplate.exchange(any(String.class), eq(HttpMethod.GET), any(HttpEntity.class),
                eq(Boolean.class))).thenReturn(ResponseEntity.ok(Boolean.TRUE));

        client.isEnrolled(learnerId, courseId, "Bearer token-value");

        String expectedUrl = BASE_URL + "/internal/enrollments/" + learnerId
                + "/courses/" + courseId + "/active";

        verify(restTemplate).exchange(eq(expectedUrl), eq(HttpMethod.GET),
                any(HttpEntity.class), eq(Boolean.class));
    }
}