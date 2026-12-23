package com.syskan.lms.enrollment.infrastructure;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.syskan.lms.enrollment.common.ApiException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.*;

import java.time.Duration;
import java.util.UUID;

@Component
public class LessonContentClient {
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record LessonContent(UUID lessonId, UUID courseId, String bodyText) {}

    private final RestClient client;

    @Autowired
    public LessonContentClient(@Value("${lms.clients.content-base-url}") String baseUrl) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(2));
        factory.setReadTimeout(Duration.ofSeconds(2));
        this.client = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
    }

    LessonContentClient(RestClient client) { this.client = client; }

    public LessonContent get(UUID id, String token) {
        try {
            LessonContent lesson = client.get().uri("/api/v1/internal/lessons/{id}/content", id)
                    .headers(h -> h.setBearerAuth(token)).retrieve().body(LessonContent.class);
            // Fail closed if Module 3 has not yet added courseId.
            if (lesson == null || !id.equals(lesson.lessonId()) || lesson.courseId() == null) throw unavailable();
            return lesson;
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode().value() == 404)
                throw new ApiException(HttpStatus.NOT_FOUND, "LESSON_NOT_FOUND", "Lesson not found");
            if (ex.getStatusCode().value() == 403)
                throw new ApiException(HttpStatus.FORBIDDEN, "LESSON_FORBIDDEN", "Lesson access denied");
            throw unavailable();
        } catch (RestClientException ex) {
            throw unavailable();
        }
    }

    private ApiException unavailable() {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "AI_UNAVAILABLE",
                "Lesson content could not be verified; create questions manually or retry later");
    }
}
