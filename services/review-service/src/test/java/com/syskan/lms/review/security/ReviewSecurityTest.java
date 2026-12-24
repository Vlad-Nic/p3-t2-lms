package com.syskan.lms.review.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.syskan.lms.review.application.RatingSummary;
import com.syskan.lms.review.application.ReviewService;
import com.syskan.lms.review.domain.Review;
import com.syskan.lms.review.domain.ReviewModerationStatus;
import com.syskan.lms.review.support.MySqlTestBase;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.Page;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class ReviewSecurityTest extends MySqlTestBase {

    @Autowired MockMvc mvc;
    @MockitoBean ReviewService reviews;

    private final UUID learner = UUID.randomUUID();
    private final UUID enrollment = UUID.randomUUID();
    private final UUID course = UUID.randomUUID();

    @Test
    void requestsWithoutATokenAre401() throws Exception {
        mvc.perform(get("/api/v1/courses/{id}/rating", course))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.path").value("/api/v1/courses/" + course + "/rating"));
    }

    @Test
    void invalidTokenIs401() throws Exception {
        mvc.perform(get("/api/v1/courses/{id}/rating", course).header("Authorization", "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void anyAuthenticatedUserCanReadRatingsAndReviews() throws Exception {
        when(reviews.getCourseRating(course)).thenReturn(new RatingSummary(course, 0.0, 0));

        mvc.perform(get("/api/v1/courses/{id}/rating", course).with(as(UUID.randomUUID(), "TRAINER")))
                .andExpect(status().isOk());
    }

    @Test
    void learnerCreatesAReviewAsThemselves() throws Exception {
        when(reviews.createReview(enrollment, learner, 5, null))
                .thenReturn(new Review(enrollment, course, learner, 5, null));

        mvc.perform(post("/api/v1/enrollments/{id}/reviews", enrollment).with(as(learner, "LEARNER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rating\":5}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.learnerId").value(learner.toString()));
    }

    @Test
    void trainerCannotCreateAReview() throws Exception {
        mvc.perform(post("/api/v1/enrollments/{id}/reviews", enrollment).with(as(learner, "TRAINER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rating\":5}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        verify(reviews, never()).createReview(any(), any(), anyInt(), any());
    }

    @Test
    void onlyLearnersReadTheirOwnReview() throws Exception {
        mvc.perform(get("/api/v1/enrollments/{id}/review", enrollment).with(as(learner, "ADMIN")))
                .andExpect(status().isForbidden());
    }

    @Test
    void onlyAdminsModerate() throws Exception {
        UUID admin = UUID.randomUUID();
        Review review = new Review(enrollment, course, learner, 1, "Spam");
        review.moderate(ReviewModerationStatus.HIDDEN, admin);
        when(reviews.moderateReview(eq(review.getId()), eq(ReviewModerationStatus.HIDDEN), eq(admin))).thenReturn(review);

        mvc.perform(patch("/api/v1/admin/reviews/{id}/moderation", review.getId()).with(as(learner, "LEARNER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"HIDDEN\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mvc.perform(patch("/api/v1/admin/reviews/{id}/moderation", review.getId()).with(as(admin, "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"HIDDEN\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.moderationStatus").value("HIDDEN"));
    }

    @Test
    void onlyAdminsListReviewsForModeration() throws Exception {
        when(reviews.getReviewsForModeration(any(), any())).thenReturn(Page.empty());

        mvc.perform(get("/api/v1/admin/reviews")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/admin/reviews").with(as(learner, "LEARNER")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mvc.perform(get("/api/v1/admin/reviews").with(as(UUID.randomUUID(), "TRAINER")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/admin/reviews").with(as(UUID.randomUUID(), "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty());
    }

    @Test
    void healthAndMetricsStayOpenForProbesAndPrometheus() throws Exception {
        mvc.perform(get("/actuator/health/readiness")).andExpect(status().isOk());
        mvc.perform(get("/actuator/prometheus"))
                .andExpect(result -> assertThat(result.getResponse().getStatus()).isNotIn(401, 403));
    }

    private static JwtRequestPostProcessor as(UUID userId, String role) {
        return jwt().jwt(j -> j.subject(userId.toString()).claim("roles", java.util.List.of(role)))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}
