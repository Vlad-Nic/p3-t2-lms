package com.syskan.lms.enrollment.infrastructure;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.syskan.lms.enrollment.common.ApiException;

import java.time.Duration;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.*;

@Component
public class CourseClient {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record CourseReference(UUID id, UUID trainerId) {
    }

    private final RestClient client;
    private final String detailPath;

    @Autowired
    public CourseClient(@Value("${lms.clients.course-base-url}") String baseUrl,
            @Value("${lms.clients.course-detail-path}") String detailPath) {

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(2));
        factory.setReadTimeout(Duration.ofSeconds(3));

        this.client = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
        this.detailPath = detailPath;
    }

    // A separate constructor lets contract tests supply an isolated mock HTTP
    // server.
    CourseClient(RestClient client, String detailPath) {

        this.client = client;
        this.detailPath = detailPath;
    }

    public CourseReference get(UUID id, String token) {

        try {

            CourseReference ref = client.get().uri(detailPath, id)
                    .headers(h -> h.setBearerAuth(token))
                    .retrieve().body(CourseReference.class);

            if (ref == null || !id.equals(ref.id()))
                throw unavailable();
            return ref;

        } catch (RestClientResponseException ex) {

            if (ex.getStatusCode().value() == 404)
                throw new ApiException(HttpStatus.NOT_FOUND, "COURSE_NOT_FOUND", "Course not found");

            if (ex.getStatusCode().value() == 403)
                throw new ApiException(HttpStatus.FORBIDDEN, "COURSE_FORBIDDEN", "Course access denied");

            throw unavailable();

        } catch (RestClientException ex) {

            throw unavailable();
        }
    }

    private ApiException unavailable() {

        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "COURSE_SERVICE_UNAVAILABLE",
                "Course ownership could not be verified");
    }
}
