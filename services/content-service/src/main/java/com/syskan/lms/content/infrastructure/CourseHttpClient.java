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
public class CourseHttpClient implements CourseClient {

    private final RestTemplate restTemplate;
    private final String baseUrl;

    public CourseHttpClient(
            RestTemplate restTemplate,
            @Value("${clients.course-service.base-url}") String baseUrl) {
        this.restTemplate = restTemplate;
        this.baseUrl = baseUrl;
    }

    @Override
    public CourseReference get(UUID courseId, String bearerToken) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(bearerToken);

        HttpEntity<Void> entity = new HttpEntity<>(headers);

        ResponseEntity<CourseReference> response = restTemplate.exchange(
                baseUrl + "/api/v1/courses/{id}",
                HttpMethod.GET,
                entity,
                CourseReference.class,
                courseId
        );

        return response.getBody();
    }
}