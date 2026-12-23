package com.syskan.lms.enrollment.api;

import com.syskan.lms.enrollment.application.*;
import com.syskan.lms.enrollment.application.AssessmentDtos.*;
import com.syskan.lms.enrollment.common.ApiException;
import com.syskan.lms.enrollment.domain.*;
import com.syskan.lms.enrollment.infrastructure.*;
import com.syskan.lms.enrollment.support.MySqlTestBase;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import jakarta.persistence.EntityManager;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.databind.json.JsonMapper;

import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AssessmentApiIntegrationTest extends MySqlTestBase {

        private final UUID course = UUID.randomUUID(), trainer = UUID.randomUUID(), other = UUID.randomUUID();
        private final UUID learner = UUID.randomUUID(), admin = UUID.randomUUID();
        private final UUID yes = UUID.randomUUID(), no = UUID.randomUUID();
        private static final String ROOT = "/api/v1";
        private final JsonMapper json = JsonMapper.builder().build();

        @Autowired
        MockMvc mvc;
        @Autowired
        AssessmentService assessments;
        @Autowired
        QuestionService questions;
        @Autowired
        EnrollmentRepository enrollments;
        @Autowired
        JdbcTemplate jdbc;
        @Autowired
        EntityManager em;

        @MockitoBean
        CourseClient courseClient;
        @MockitoBean
        JwtDecoder decoder;

        @BeforeEach
        void arrange() {

                when(decoder.decode("trainer")).thenReturn(jwt("trainer", trainer, "TRAINER"));
                when(decoder.decode("other")).thenReturn(jwt("other", other, "TRAINER"));
                when(decoder.decode("learner")).thenReturn(jwt("learner", learner, "LEARNER"));
                when(decoder.decode("admin")).thenReturn(jwt("admin", admin, "ADMIN"));
                when(decoder.decode("stranger")).thenReturn(jwt("stranger", other, "LEARNER"));
                when(decoder.decode("invalid")).thenThrow(new BadJwtException("Invalid token"));
                when(courseClient.get(eq(course), anyString()))
                                .thenReturn(new CourseClient.CourseReference(course, trainer));
        }

        @Test
        void trainerAssessmentAndQuestionManagement() throws Exception {

                String id = identifier(mvc
                                .perform(auth(post(ROOT + "/courses/{courseId}/assessments", course), "trainer")
                                                .contentType(MediaType.APPLICATION_JSON)
                                                .content(json.writeValueAsString(assessment())))
                                .andExpect(status().isCreated()).andReturn());
                mvc.perform(auth(get(ROOT + "/courses/{courseId}/assessments", course), "trainer"))
                                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(id));
                mvc.perform(auth(put(ROOT + "/assessments/{id}", id), "trainer")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json.writeValueAsString(new AssessmentRequest("Updated", "Description", 80))))
                                .andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Updated"));
                String question = identifier(mvc.perform(auth(post(ROOT + "/assessments/{id}/questions", id), "trainer")
                                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(question())))
                                .andExpect(status().isCreated()).andReturn());
                mvc.perform(auth(get(ROOT + "/assessments/{id}", id), "trainer"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.questions[0].correctAnswers[0]").value(yes.toString()));
                mvc.perform(auth(get(ROOT + "/assessments/{id}/questions", id), "trainer"))
                                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(question));
                mvc.perform(auth(put(ROOT + "/questions/{id}", question), "trainer")
                                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(question())))
                                .andExpect(status().isOk());
                mvc.perform(auth(delete(ROOT + "/questions/{id}", question), "trainer"))
                                .andExpect(status().isNoContent());

                mvc.perform(auth(post(ROOT + "/assessments/{id}/publish", id), "trainer"))
                                .andExpect(status().isConflict())
                                .andExpect(jsonPath("$.code").value("INVALID_CONFIGURATION"));
                questions.add(UUID.fromString(id), trainer, question());
                mvc.perform(auth(post(ROOT + "/assessments/{id}/publish", id), "trainer"))
                                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PUBLISHED"));
                mvc.perform(auth(post(ROOT + "/assessments/{id}/close", id), "trainer"))
                                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CLOSED"));
                UUID draft = assessments.create(course, trainer, assessment()).id();
                mvc.perform(auth(delete(ROOT + "/assessments/{id}", draft), "trainer"))
                                .andExpect(status().isNoContent());
                mvc.perform(auth(get(ROOT + "/assessments/{id}", draft), "trainer"))
                                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("NOT_FOUND"));
                verify(courseClient, atLeastOnce()).get(course, "trainer");
        }

        @Test
        void learnerCanReadSubmitAndSeeOnlyOwnAttempts() throws Exception {

                UUID id = assessments.create(course, trainer, assessment()).id();
                UUID q = questions.add(id, trainer, question()).id();
                assessments.publish(id);
                Enrollment enrollment = new Enrollment(learner, course, Instant.now());
                enrollment.confirm(Instant.now());
                enrollments.saveAndFlush(enrollment);

                mvc.perform(auth(get(ROOT + "/courses/{id}/learner-assessments", course), "learner"))
                                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(id.toString()));
                mvc.perform(auth(get(ROOT + "/learner-assessments/{id}", id), "learner"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.questions[0].correctAnswers").doesNotExist());
                String body = json.writeValueAsString(
                                new SubmissionRequest(List.of(new AnswerSubmission(q, List.of(yes)))));
                String attempt = identifier(mvc.perform(auth(post(ROOT + "/assessments/{id}/attempts", id), "learner")
                                .contentType(MediaType.APPLICATION_JSON).content(body))
                                .andExpect(status().isCreated()).andExpect(jsonPath("$.passed").value(true))
                                .andReturn());
                mvc.perform(auth(get(ROOT + "/attempts"), "learner"))
                                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(attempt));
                mvc.perform(auth(get(ROOT + "/attempts/{id}", attempt), "learner"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.learnerId").value(learner.toString()));
                mvc.perform(auth(get(ROOT + "/attempts/{id}", attempt), "stranger"))
                                .andExpect(status().isNotFound());
                mvc.perform(auth(get(ROOT + "/assessments/{id}/results", id), "trainer"))
                                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(attempt));
                mvc.perform(auth(get(ROOT + "/assessments/{id}/results", id), "admin"))
                                .andExpect(status().isOk());
                mvc.perform(auth(get(ROOT + "/assessments/{id}/results", id), "other"))
                                .andExpect(status().isForbidden());
                mvc.perform(auth(post(ROOT + "/assessments/{id}/attempts", id), "stranger")
                                .contentType(MediaType.APPLICATION_JSON).content(body))
                                .andExpect(status().isForbidden())
                                .andExpect(jsonPath("$.code").value("ENROLLMENT_REQUIRED"));
        }

        @Test
        void securityRejectsSpoofedHeadersTokensAndWrongRoles() throws Exception {

                mvc.perform(get(ROOT + "/courses/{id}/assessments", course)
                                .header("X-User-Id", trainer).header("X-User-Roles", "TRAINER"))
                                .andExpect(status().isUnauthorized())
                                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
                mvc.perform(auth(get(ROOT + "/courses/{id}/assessments", course), "invalid"))
                                .andExpect(status().isUnauthorized());
                mvc.perform(auth(get(ROOT + "/courses/{id}/assessments", course), "learner"))
                                .andExpect(status().isForbidden());
                mvc.perform(auth(get(ROOT + "/attempts"), "trainer"))
                                .andExpect(status().isForbidden());
                mvc.perform(auth(get(ROOT + "/courses/{id}/assessments", course), "other"))
                                .andExpect(status().isForbidden())
                                .andExpect(jsonPath("$.code").value("COURSE_OWNERSHIP_REQUIRED"));
                mvc.perform(auth(get(ROOT + "/courses/{id}/assessments", course), "admin"))
                                .andExpect(status().isOk());
                mvc.perform(get("/actuator/prometheus"))
                                .andExpect(result -> org.assertj.core.api.Assertions.assertThat(
                                                result.getResponse().getStatus()).isNotIn(401, 403));
                mvc.perform(get("/actuator/health")).andExpect(status().isOk());
                verify(courseClient, never()).get(course, "learner");
        }

        @Test
        void malformedInvalidAndMissingRequestsUseStandardErrors() throws Exception {

                String path = ROOT + "/courses/" + course + "/assessments";
                mvc.perform(auth(post(path), "trainer").contentType(MediaType.APPLICATION_JSON).content("{"))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
                mvc.perform(auth(post(path), "trainer").contentType(MediaType.APPLICATION_JSON)
                                .content("{\"title\":\" \",\"passingPercentage\":101}"))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                                .andExpect(jsonPath("$.fieldErrors").isArray());
                mvc.perform(auth(get(ROOT + "/assessments/not-a-uuid"), "trainer"))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));
                mvc.perform(auth(put(ROOT + "/questions/{id}", UUID.randomUUID()), "trainer")
                                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(question())))
                                .andExpect(status().isNotFound());
                when(courseClient.get(course, "trainer")).thenThrow(new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                                "COURSE_SERVICE_UNAVAILABLE", "Course ownership could not be verified"));
                mvc.perform(auth(post(path), "trainer").contentType(MediaType.APPLICATION_JSON)
                                .content(json.writeValueAsString(assessment())))
                                .andExpect(status().isServiceUnavailable());
                assertThat(assessments.list(course)).isEmpty();
        }

        @Test
        void completedLearnerCanViewButCannotSubmit() throws Exception {
                UUID id = assessments.create(
                                course, trainer, assessment()).id();

                UUID q = questions.add(id, trainer, question()).id();

                assessments.publish(id);

                Enrollment enrollment = new Enrollment(
                                learner, course, Instant.now());

                enrollment.confirm(Instant.now());
                enrollments.saveAndFlush(enrollment);

                em.flush();

                jdbc.update(
                                "UPDATE enrollments SET status = 'COMPLETED' WHERE id = ?",
                                enrollment.getId().toString());

                em.clear();

                // Viewing assessments is still allowed.
                mvc.perform(auth(
                                get(ROOT + "/learner-assessments/{id}", id),
                                "learner"))
                                .andExpect(status().isOk());

                String body = json.writeValueAsString(
                                new SubmissionRequest(List.of(
                                                new AnswerSubmission(q, List.of(yes)))));

                // Submitting assessments is forbidden.
                mvc.perform(auth(
                                post(ROOT + "/assessments/{id}/attempts", id),
                                "learner")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                                .andExpect(status().isForbidden())
                                .andExpect(jsonPath("$.code")
                                                .value("ENROLLMENT_REQUIRED"));
        }

        private Jwt jwt(String token, UUID user, String role) {

                return Jwt.withTokenValue(token).header("alg", "RS256").subject(user.toString())
                                .claim("roles", List.of(role)).claim("status", "ACTIVE").build();
        }

        private AssessmentRequest assessment() {
                return new AssessmentRequest("Quiz", null, 70);
        }

        private QuestionRequest question() {

                return new QuestionRequest(1, "Question?", QuestionType.SINGLE_CHOICE, 1,
                                List.of(new Option(yes, "Yes"), new Option(no, "No")), List.of(yes));
        }

        private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder request, String token) {

                return request.header("Authorization", "Bearer " + token);
        }

        private String identifier(MvcResult result) throws Exception {

                return json.readTree(result.getResponse().getContentAsString()).get("id").asText();
        }
}
