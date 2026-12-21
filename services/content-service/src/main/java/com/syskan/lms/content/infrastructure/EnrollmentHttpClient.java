package com.syskan.lms.content.infrastructure;

import java.util.Map;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

@Component
public class EnrollmentHttpClient implements EnrollmentClient {

    private final RestTemplate restTemplate;
    private final String baseUrl;

    public EnrollmentHttpClient(
            RestTemplate restTemplate,
            @Value("${clients.enrollment-service.base-url}") String baseUrl) {
        this.restTemplate = restTemplate;
        this.baseUrl = baseUrl;
    }

    @Override
    public void synchronizeCompletion(UUID learnerId, UUID courseId) {
        // Endpoint not yet agreed/available.
        // Leave as no-op for now to avoid calling a nonexistent route.
    }

    @Override
    public boolean isEnrolled(UUID courseId, String bearerToken) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(bearerToken);

        HttpEntity<Void> entity = new HttpEntity<>(headers);

        ResponseEntity<Map> response = restTemplate.exchange(
                baseUrl + "/api/v1/courses/{courseId}/enrollments/me",
                HttpMethod.GET,
                entity,
                Map.class,
                courseId
        );

        Object enrolled = response.getBody() == null ? null : response.getBody().get("enrolled");
        return Boolean.TRUE.equals(enrolled);
    }
}