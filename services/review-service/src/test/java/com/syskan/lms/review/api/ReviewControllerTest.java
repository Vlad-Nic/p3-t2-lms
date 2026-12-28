package com.syskan.lms.review.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.syskan.lms.review.application.RatingSummary;
import com.syskan.lms.review.application.ReviewService;
import com.syskan.lms.review.common.ApiException;
import com.syskan.lms.review.common.GlobalExceptionHandler;
import com.syskan.lms.review.domain.Review;
import com.syskan.lms.review.domain.ReviewModerationStatus;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.core.PropertyReferenceException;
import org.springframework.data.core.TypeInformation;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.ErrorResponseException;

@ExtendWith(MockitoExtension.class)
class ReviewControllerTest {

    @Mock
    private ReviewService reviewService;

    private MockMvc mvc;

    private final UUID enrollmentId = UUID.randomUUID();
    private final UUID courseId = UUID.randomUUID();
    private final UUID learnerId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new ReviewController(reviewService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .build();
    }

    @Test
    void createReviewReturns201WithTheReview() throws Exception {
        Review review = new Review(enrollmentId, courseId, learnerId, 5, "Great");
        when(reviewService.createReview(enrollmentId, learnerId, 5, "Great")).thenReturn(review);

        mvc.perform(post("/api/v1/enrollments/{id}/reviews", enrollmentId)
                        .principal(caller(learnerId, "LEARNER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":5,\"comment\":\"Great\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(review.getId().toString()))
                .andExpect(jsonPath("$.enrollmentId").value(enrollmentId.toString()))
                .andExpect(jsonPath("$.courseId").value(courseId.toString()))
                .andExpect(jsonPath("$.learnerId").value(learnerId.toString()))
                .andExpect(jsonPath("$.rating").value(5))
                .andExpect(jsonPath("$.comment").value("Great"))
                .andExpect(jsonPath("$.moderationStatus").value("VISIBLE"));
    }

    @Test
    void createReviewWithRatingOutOfRangeIs400WithFieldErrors() throws Exception {
        mvc.perform(post("/api/v1/enrollments/{id}/reviews", enrollmentId)
                        .principal(caller(learnerId, "LEARNER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("rating"))
                .andExpect(jsonPath("$.path").value("/api/v1/enrollments/" + enrollmentId + "/reviews"));
    }

    @Test
    void createReviewWithCommentOver2000CharactersIs400() throws Exception {
        String comment = "a".repeat(2001);
        mvc.perform(post("/api/v1/enrollments/{id}/reviews", enrollmentId)
                        .principal(caller(learnerId, "LEARNER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":4,\"comment\":\"" + comment + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("comment"));
    }

    @Test
    void createReviewWithMalformedJsonIs400() throws Exception {
        mvc.perform(post("/api/v1/enrollments/{id}/reviews", enrollmentId)
                        .principal(caller(learnerId, "LEARNER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    }

    @Test
    void serviceErrorsKeepTheirStatusAndCode() throws Exception {
        when(reviewService.createReview(enrollmentId, learnerId, 3, null))
                .thenThrow(new ApiException(HttpStatus.CONFLICT, "REVIEW_DUPLICATE", "This enrollment already has a review"));

        mvc.perform(post("/api/v1/enrollments/{id}/reviews", enrollmentId)
                        .principal(caller(learnerId, "LEARNER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":3}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.code").value("REVIEW_DUPLICATE"))
                .andExpect(jsonPath("$.message").value("This enrollment already has a review"))
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.fieldErrors").isEmpty());
    }

    @Test
    void getMyReviewReturnsIt() throws Exception {
        Review review = new Review(enrollmentId, courseId, learnerId, 4, null);
        when(reviewService.getMyReview(enrollmentId, learnerId)).thenReturn(review);

        mvc.perform(get("/api/v1/enrollments/{id}/review", enrollmentId).principal(caller(learnerId, "LEARNER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(review.getId().toString()))
                .andExpect(jsonPath("$.rating").value(4));
    }

    @Test
    void invalidUuidInThePathIs400() throws Exception {
        mvc.perform(get("/api/v1/enrollments/{id}/review", "not-a-uuid").principal(caller(learnerId, "LEARNER")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));
    }

    @Test
    void courseReviewsDefaultToNewestFirstPagesOf20() throws Exception {
        Review review = new Review(enrollmentId, courseId, learnerId, 5, "Nice");
        when(reviewService.getCourseReviews(eq(courseId), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(review), PageRequest.of(0, 20), 1));

        mvc.perform(get("/api/v1/courses/{id}/reviews", courseId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(review.getId().toString()))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1));

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(reviewService).getCourseReviews(eq(courseId), pageable.capture());
        assertThat(pageable.getValue().getPageSize()).isEqualTo(20);
        assertThat(pageable.getValue().getSort().getOrderFor("createdAt").getDirection()).isEqualTo(Sort.Direction.DESC);
    }

    @Test
    void courseReviewsAcceptPageAndSize() throws Exception {
        when(reviewService.getCourseReviews(eq(courseId), any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));

        mvc.perform(get("/api/v1/courses/{id}/reviews", courseId).param("page", "2").param("size", "5"))
                .andExpect(status().isOk());

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(reviewService).getCourseReviews(eq(courseId), pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isEqualTo(2);
        assertThat(pageable.getValue().getPageSize()).isEqualTo(5);
    }

    @Test
    void sortingByAnUnknownFieldIs400() throws Exception {
        when(reviewService.getCourseReviews(eq(courseId), any(Pageable.class)))
                .thenThrow(new PropertyReferenceException("bogus", TypeInformation.of(Review.class), List.of()));

        mvc.perform(get("/api/v1/courses/{id}/reviews", courseId).param("sort", "bogus"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_SORT"));
    }

    @Test
    void courseRatingReturnsTheSummary() throws Exception {
        when(reviewService.getCourseRating(courseId)).thenReturn(new RatingSummary(courseId, 4.5, 2));

        mvc.perform(get("/api/v1/courses/{id}/rating", courseId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.courseId").value(courseId.toString()))
                .andExpect(jsonPath("$.averageRating").value(4.5))
                .andExpect(jsonPath("$.reviewCount").value(2));
    }

    @Test
    void adminReviewListDefaultsToEveryStatusNewestFirst() throws Exception {
        Review review = new Review(enrollmentId, courseId, learnerId, 2, "Meh");
        when(reviewService.getReviewsForModeration(eq(null), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(review), PageRequest.of(0, 20), 1));

        mvc.perform(get("/api/v1/admin/reviews").principal(caller(UUID.randomUUID(), "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(review.getId().toString()))
                .andExpect(jsonPath("$.content[0].moderationStatus").value("VISIBLE"))
                .andExpect(jsonPath("$.totalElements").value(1));

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(reviewService).getReviewsForModeration(eq(null), pageable.capture());
        assertThat(pageable.getValue().getPageSize()).isEqualTo(20);
        assertThat(pageable.getValue().getSort().getOrderFor("createdAt").getDirection()).isEqualTo(Sort.Direction.DESC);
    }

    @Test
    void adminReviewListFiltersByStatus() throws Exception {
        when(reviewService.getReviewsForModeration(eq(ReviewModerationStatus.HIDDEN), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        mvc.perform(get("/api/v1/admin/reviews").param("status", "HIDDEN").param("page", "1").param("size", "5")
                        .principal(caller(UUID.randomUUID(), "ADMIN")))
                .andExpect(status().isOk());

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(reviewService).getReviewsForModeration(eq(ReviewModerationStatus.HIDDEN), pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isEqualTo(1);
        assertThat(pageable.getValue().getPageSize()).isEqualTo(5);
    }

    @Test
    void adminReviewListWithAnUnknownStatusIs400() throws Exception {
        mvc.perform(get("/api/v1/admin/reviews").param("status", "WAITING").principal(caller(UUID.randomUUID(), "ADMIN")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));
    }

    @Test
    void adminCanModerateAReview() throws Exception {
        UUID admin = UUID.randomUUID();
        Review review = new Review(enrollmentId, courseId, learnerId, 1, "Spam");
        review.moderate(ReviewModerationStatus.HIDDEN, admin);
        when(reviewService.moderateReview(review.getId(), ReviewModerationStatus.HIDDEN, admin)).thenReturn(review);

        mvc.perform(patch("/api/v1/admin/reviews/{id}/moderation", review.getId())
                        .principal(caller(admin, "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"HIDDEN\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.moderationStatus").value("HIDDEN"));
    }

    @Test
    void moderationWithAnUnknownStatusIs400() throws Exception {
        mvc.perform(patch("/api/v1/admin/reviews/{id}/moderation", UUID.randomUUID())
                        .principal(caller(learnerId, "LEARNER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"WAITING\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    }

    @Test
    void moderationWithoutAStatusIs400() throws Exception {
        mvc.perform(patch("/api/v1/admin/reviews/{id}/moderation", UUID.randomUUID())
                        .principal(caller(learnerId, "LEARNER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("status"));
    }

    @Test
    void wrongHttpMethodKeepsSpringsStatus() throws Exception {
        mvc.perform(delete("/api/v1/courses/{id}/rating", courseId))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
    }

    @Test
    void nonStandardStatusFromSpringIsPassedThrough() throws Exception {
        when(reviewService.getCourseRating(courseId)).thenThrow(new ErrorResponseException(HttpStatusCode.valueOf(499)));

        mvc.perform(get("/api/v1/courses/{id}/rating", courseId))
                .andExpect(status().is(499))
                .andExpect(jsonPath("$.code").value("REQUEST_FAILED"));
    }

    @Test
    void unexpectedErrorsBecome500WithoutDetails() throws Exception {
        when(reviewService.getCourseRating(courseId)).thenThrow(new IllegalStateException("database password leaked"));

        mvc.perform(get("/api/v1/courses/{id}/rating", courseId))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.message").value("Unexpected error"));
    }

    private static JwtAuthenticationToken caller(UUID userId, String role) {
        Jwt jwt = Jwt.withTokenValue("token").header("alg", "RS256").subject(userId.toString())
                .claim("roles", List.of(role)).build();
        return new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority("ROLE_" + role)));
    }
}
