package com.revature.p2.team.lms.review.controller;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import com.jayway.jsonpath.JsonPath;
import com.revature.p2.team.lms.common.logging.TraceIdFilter;
import com.revature.p2.team.lms.common.security.AuthenticatedUser;
import com.revature.p2.team.lms.common.security.JwtService;
import com.revature.p2.team.lms.common.security.RoleName;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ReviewControllerTest {

    private static final Long ADMIN_ID = 900L;

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private TraceIdFilter traceIdFilter;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private MockMvc mvc;

    private Long courseId;
    private Long otherCourseId;
    private Long completedEnrollmentId;
    private Long activeEnrollmentId;
    private Long otherLearnersEnrollmentId;
    private String learnerToken;
    private String adminToken;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(traceIdFilter)
                .apply(springSecurity())
                .build();

        courseId = insertCourse("M5 review test course", "PUBLISHED");
        otherCourseId = insertCourse("M5 review test course without reviews", "PUBLISHED");
        Long learnerId = insertUser("review.learner@example.com");
        Long otherLearnerId = insertUser("review.other@example.com");
        completedEnrollmentId = insertEnrollment(learnerId, courseId, "COMPLETED");
        activeEnrollmentId = insertEnrollment(learnerId, otherCourseId, "ACTIVE");
        otherLearnersEnrollmentId = insertEnrollment(otherLearnerId, courseId, "COMPLETED");

        learnerToken = jwtService.issue(new AuthenticatedUser(learnerId, "review.learner@example.com", Set.of(RoleName.LEARNER)));
        adminToken = jwtService.issue(new AuthenticatedUser(ADMIN_ID, "review.admin@example.com", Set.of(RoleName.ADMIN)));
    }

    private Long insertUser(String email) {
        jdbcTemplate.update(
                "INSERT INTO users (email, password_hash, first_name, last_name) VALUES (?, ?, ?, ?)",
                email, "hash", "Test", "User");
        return jdbcTemplate.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, email);
    }

    private Long insertCourse(String title, String status) {
        jdbcTemplate.update("INSERT INTO courses (title, description, status) VALUES (?, ?, ?)",
                title, "Course used by the review tests", status);
        return jdbcTemplate.queryForObject("SELECT MAX(id) FROM courses WHERE title = ?", Long.class, title);
    }

    private Long insertEnrollment(Long learnerId, Long courseId, String status) {
        jdbcTemplate.update(
                "INSERT INTO enrollment (learner_id, course_id, status) VALUES (?, ?, ?)",
                learnerId, courseId, status);
        return jdbcTemplate.queryForObject(
                "SELECT id FROM enrollment WHERE learner_id = ? AND course_id = ?", Long.class, learnerId, courseId);
    }

    private ResultActions postReview(Long enrollmentId, String json, String token) throws Exception {
        var request = post("/api/v1/enrollments/{id}/reviews", enrollmentId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json);
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        return mvc.perform(request);
    }

    private Long createReview() throws Exception {
        String body = postReview(completedEnrollmentId, "{\"rating\":4,\"content\":\"Great course\"}", learnerToken)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private ResultActions moderate(Long reviewId, String json, String token) throws Exception {
        return mvc.perform(patch("/api/v1/reviews/{id}/moderation", reviewId)
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    @Test
    void learnerCanReviewCompletedEnrollment() throws Exception {
        postReview(completedEnrollmentId, "{\"rating\":5,\"content\":\"Loved it\"}", learnerToken)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.enrollmentId").value(completedEnrollmentId))
                .andExpect(jsonPath("$.courseId").value(courseId))
                .andExpect(jsonPath("$.rating").value(5))
                .andExpect(jsonPath("$.content").value("Loved it"))
                .andExpect(jsonPath("$.moderationStatus").value("WAITING"));
    }

    @Test
    void reviewWithoutTokenIsUnauthorized() throws Exception {
        postReview(completedEnrollmentId, "{\"rating\":5}", null)
                .andExpect(status().isUnauthorized());
    }

    @Test
    void ratingOutsideOneToFiveIsBadRequest() throws Exception {
        postReview(completedEnrollmentId, "{\"rating\":7}", learnerToken)
                .andExpect(status().isBadRequest());
    }

    @Test
    void missingRatingIsBadRequest() throws Exception {
        postReview(completedEnrollmentId, "{\"content\":\"No stars\"}", learnerToken)
                .andExpect(status().isBadRequest());
    }

    @Test
    void incompleteEnrollmentIsForbidden() throws Exception {
        postReview(activeEnrollmentId, "{\"rating\":3}", learnerToken)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("REVIEW_NOT_ALLOWED"));
    }

    @Test
    void someoneElsesEnrollmentIsForbidden() throws Exception {
        postReview(otherLearnersEnrollmentId, "{\"rating\":3}", learnerToken)
                .andExpect(status().isForbidden());
    }

    @Test
    void unknownEnrollmentIsNotFound() throws Exception {
        postReview(999999L, "{\"rating\":3}", learnerToken)
                .andExpect(status().isNotFound());
    }

    @Test
    void secondReviewForSameEnrollmentIsConflict() throws Exception {
        createReview();

        postReview(completedEnrollmentId, "{\"rating\":2}", learnerToken)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("REVIEW_DUPLICATE"));
    }

    @Test
    void moderationQueueIsForbiddenForLearner() throws Exception {
        mvc.perform(get("/api/v1/reviews/moderation-queue").header("Authorization", "Bearer " + learnerToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminSeesWaitingReviewInModerationQueue() throws Exception {
        Long reviewId = createReview();

        mvc.perform(get("/api/v1/reviews/moderation-queue").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(reviewId))
                .andExpect(jsonPath("$[0].moderationStatus").value("WAITING"))
                .andExpect(jsonPath("$[0].courseTitle").value("M5 review test course"))
                .andExpect(jsonPath("$[0].learnerName").value("Test User"));
    }

    @Test
    void learnerCannotModerate() throws Exception {
        Long reviewId = createReview();

        moderate(reviewId, "{\"status\":\"PUBLISHED\"}", learnerToken)
                .andExpect(status().isForbidden());
    }

    @Test
    void moderationWithoutStatusIsBadRequest() throws Exception {
        Long reviewId = createReview();

        moderate(reviewId, "{}", adminToken)
                .andExpect(status().isBadRequest());
    }

    @Test
    void publishedReviewAppearsOnCoursePageAndInRating() throws Exception {
        Long reviewId = createReview();

        mvc.perform(get("/api/v1/courses/{id}/reviews", courseId).header("Authorization", "Bearer " + learnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        moderate(reviewId, "{\"status\":\"PUBLISHED\"}", adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.moderationStatus").value("PUBLISHED"));

        mvc.perform(get("/api/v1/courses/{id}/reviews", courseId).header("Authorization", "Bearer " + learnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(reviewId));

        mvc.perform(get("/api/v1/courses/{id}/rating", courseId).header("Authorization", "Bearer " + learnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.courseId").value(courseId))
                .andExpect(jsonPath("$.averageRating").value(4.0))
                .andExpect(jsonPath("$.reviewCount").value(1));
    }

    @Test
    void ratingForCourseWithoutReviewsIsZero() throws Exception {
        mvc.perform(get("/api/v1/courses/{id}/rating", otherCourseId).header("Authorization", "Bearer " + learnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.averageRating").value(0.0))
                .andExpect(jsonPath("$.reviewCount").value(0));
    }

    @Test
    void reviewsAndRatingForHiddenCourseAreNotFound() throws Exception {
        Long draftCourseId = insertCourse("M5 review test draft course", "DRAFT");

        mvc.perform(get("/api/v1/courses/{id}/reviews", draftCourseId).header("Authorization", "Bearer " + learnerToken))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/courses/{id}/rating", draftCourseId).header("Authorization", "Bearer " + learnerToken))
                .andExpect(status().isNotFound());
    }

    @Test
    void myReviewIsNotFoundBeforeReviewing() throws Exception {
        mvc.perform(get("/api/v1/enrollments/{id}/review", completedEnrollmentId).header("Authorization", "Bearer " + learnerToken))
                .andExpect(status().isNotFound());
    }

    @Test
    void myReviewShowsItsModerationStatusAfterReviewing() throws Exception {
        Long reviewId = createReview();

        mvc.perform(get("/api/v1/enrollments/{id}/review", completedEnrollmentId).header("Authorization", "Bearer " + learnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(reviewId))
                .andExpect(jsonPath("$.moderationStatus").value("WAITING"));
    }

    @Test
    void anotherLearnersReviewIsForbidden() throws Exception {
        mvc.perform(get("/api/v1/enrollments/{id}/review", otherLearnersEnrollmentId).header("Authorization", "Bearer " + learnerToken))
                .andExpect(status().isForbidden());
    }
}
