package com.syskan.lms.enrollment.api;

import com.syskan.lms.enrollment.support.MySqlTestBase;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = "lms.enrollment.requests-enabled=true")
@AutoConfigureMockMvc
class EnrollmentApiIntegrationTest extends MySqlTestBase {
    private static final String ROOT = "/api/v1";
    private final UUID learner = UUID.randomUUID(), course = UUID.randomUUID();
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @MockitoBean JwtDecoder decoder;

    @BeforeEach
    void arrange() {
        when(decoder.decode("learner")).thenReturn(jwt("learner", learner, "LEARNER"));
        when(decoder.decode("other")).thenReturn(jwt("other", UUID.randomUUID(), "LEARNER"));
        when(decoder.decode("trainer")).thenReturn(jwt("trainer", UUID.randomUUID(), "TRAINER"));
        when(decoder.decode("admin")).thenReturn(jwt("admin", UUID.randomUUID(), "ADMIN"));
    }

    @Test
    void acceptedLocationOwnerAdminHistoryAndDuplicate() throws Exception {
        var result = mvc.perform(post(ROOT + "/courses/{id}/enrollments", course)
                .header("Authorization", "Bearer learner").header("X-User-Id", UUID.randomUUID().toString()))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.learnerId").value(learner.toString()))
                .andExpect(jsonPath("$.courseId").value(course.toString())).andReturn();
        String id = JsonMapper.builder().build().readTree(result.getResponse().getContentAsString())
                .path("enrollmentId").asText();
        String location = ROOT + "/enrollments/" + id;
        assertThat(result.getResponse().getHeader("Location")).isEqualTo(location);
        for (String token : List.of("learner", "admin")) {
            mvc.perform(get(location).header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PENDING"));
        }
        mvc.perform(get(location).header("Authorization", "Bearer other")).andExpect(status().isForbidden());
        mvc.perform(get(location).header("Authorization", "Bearer trainer")).andExpect(status().isForbidden());
        mvc.perform(get(ROOT + "/enrollments").header("Authorization", "Bearer learner"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].enrollmentId").value(id));
        mvc.perform(get(ROOT + "/enrollments").header("Authorization", "Bearer other"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(post(ROOT + "/courses/{id}/enrollments", course).header("Authorization", "Bearer learner"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DUPLICATE_ENROLLMENT"));
    }

    @Test
    void roleAndAuthenticationAndMissingEnrollment() throws Exception {
        mvc.perform(post(ROOT + "/courses/{id}/enrollments", course)).andExpect(status().isUnauthorized());
        mvc.perform(get(ROOT + "/enrollments")).andExpect(status().isUnauthorized());
        for (String role : List.of("trainer", "admin")) {
            mvc.perform(post(ROOT + "/courses/{id}/enrollments", course).header("Authorization", "Bearer " + role))
                    .andExpect(status().isForbidden());
            mvc.perform(get(ROOT + "/enrollments").header("Authorization", "Bearer " + role))
                    .andExpect(status().isForbidden());
        }
        mvc.perform(get(ROOT + "/enrollments/{id}", UUID.randomUUID()).header("Authorization", "Bearer learner"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("ENROLLMENT_NOT_FOUND"));
        mvc.perform(post(ROOT + "/courses/not-a-uuid/enrollments").header("Authorization", "Bearer learner"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void eligibilityUsesJwtSubjectAndOnlyConfirmedOrCompletedStatuses() throws Exception {
        String path = ROOT + "/courses/{id}/enrollments/me";
        mvc.perform(get(path, course).header("Authorization", "Bearer learner"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.enrolled").value(false));
        var created = mvc.perform(post(ROOT + "/courses/{id}/enrollments", course)
                .header("Authorization", "Bearer learner")).andExpect(status().isAccepted()).andReturn();
        String id = JsonMapper.builder().build().readTree(created.getResponse().getContentAsString())
                .path("enrollmentId").asText();
        for (String state : List.of("PENDING", "CONFIRMED", "COMPLETED", "REJECTED", "CANCELLED")) {
            jdbc.update("UPDATE enrollments SET status = ? WHERE id = ?", state, id);
            mvc.perform(get(path, course).header("Authorization", "Bearer learner"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.enrolled").value(state.equals("CONFIRMED") || state.equals("COMPLETED")));
        }
        jdbc.update("UPDATE enrollments SET status = 'CONFIRMED' WHERE id = ?", id);
        mvc.perform(get(path, course).header("Authorization", "Bearer other")
                .header("X-User-Id", learner.toString()).param("learnerId", learner.toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.enrolled").value(false));
        mvc.perform(get(path, UUID.randomUUID()).header("Authorization", "Bearer learner"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.enrolled").value(false));
        mvc.perform(get(path, course)).andExpect(status().isUnauthorized());
        for (String role : List.of("trainer", "admin")) {
            mvc.perform(get(path, course).header("Authorization", "Bearer " + role))
                    .andExpect(status().isForbidden());
        }
        mvc.perform(get(path, "not-a-uuid").header("Authorization", "Bearer learner"))
                .andExpect(status().isBadRequest());
    }

    private Jwt jwt(String token, UUID subject, String role) {
        return Jwt.withTokenValue(token).header("alg", "RS256").subject(subject.toString())
                .claim("roles", List.of(role)).claim("status", "ACTIVE").build();
    }

    @AfterEach
    void cleanup() {
        jdbc.update("DELETE FROM outbox WHERE created_by = ?", learner.toString());
        jdbc.update("DELETE FROM saga_state WHERE created_by = ?", learner.toString());
        jdbc.update("DELETE FROM enrollments WHERE learner_id = ?", learner.toString());
    }
}
