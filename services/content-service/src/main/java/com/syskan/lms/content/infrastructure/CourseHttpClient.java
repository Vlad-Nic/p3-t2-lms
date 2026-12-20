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

    public CourseHttpClient(RestTemplate restTemplate,
                            @Value("${clients.course-service.base-url}") String baseUrl) {
        this.restTemplate = restTemplate;
        this.baseUrl = baseUrl;
    }

    @Override
    public CourseReference get(UUID courseId, String bearerToken) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(stripBearerPrefix(bearerToken));

        HttpEntity<Void> entity = new HttpEntity<>(headers);

        ResponseEntity<CourseReference> response = restTemplate.exchange(
                baseUrl + "/internal/courses/" + courseId,
                HttpMethod.GET,
                entity,
                CourseReference.class
        );

        return response.getBody();
    }

    private String stripBearerPrefix(String token) {
        if (token != null && token.startsWith("Bearer ")) {
            return token.substring(7);
        }
        return token;
    }
}