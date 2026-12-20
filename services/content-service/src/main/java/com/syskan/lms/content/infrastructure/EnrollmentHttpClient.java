package com.syskan.lms.content.infrastructure;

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

    public EnrollmentHttpClient(RestTemplate restTemplate,
                                @Value("${clients.enrollment-service.base-url}") String baseUrl) {
        this.restTemplate = restTemplate;
        this.baseUrl = baseUrl;
    }

    @Override
    public void synchronizeCompletion(UUID learnerId, UUID courseId) {
        restTemplate.postForLocation(
                baseUrl + "/internal/enrollments/" + learnerId + "/courses/" + courseId + "/completion-sync",
                null
        );
    }

    @Override
    public boolean isEnrolled(UUID learnerId, UUID courseId, String bearerToken) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(stripBearerPrefix(bearerToken));

        HttpEntity<Void> entity = new HttpEntity<>(headers);

        ResponseEntity<Boolean> response = restTemplate.exchange(
                baseUrl + "/internal/enrollments/" + learnerId + "/courses/" + courseId + "/active",
                HttpMethod.GET,
                entity,
                Boolean.class
        );

        return Boolean.TRUE.equals(response.getBody());
    }

    private String stripBearerPrefix(String token) {
        if (token != null && token.startsWith("Bearer ")) {
            return token.substring(7);
        }
        return token;
    }
}