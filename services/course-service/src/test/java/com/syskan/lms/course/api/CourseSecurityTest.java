package com.syskan.lms.course.api;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.syskan.lms.course.domain.Category;
import com.syskan.lms.course.domain.Course;
import com.syskan.lms.course.infrastructure.CategoryRepository;
import com.syskan.lms.course.infrastructure.CourseRepository;
import com.syskan.lms.course.support.MySqlTestBase;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

// End-to-end security tests with the real Spring Security filter chain enabled.
// Only JwtDecoder is stubbed so tests do not call a live identity-service JWKS endpoint.
@SpringBootTest
class CourseSecurityTest extends MySqlTestBase {
    private static final String URL = "/api/v1/courses";

    @Autowired WebApplicationContext context;
    @Autowired CourseRepository courses;
    @Autowired CategoryRepository categories;
    @MockitoBean JwtDecoder jwtDecoder;

    private MockMvc mvc;
    private UUID trainerId;
    private UUID otherTrainerId;
    private UUID learnerId;
    private UUID adminId;
    private UUID draftCourseId;
    private UUID publishedCourseId;

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        courses.deleteAll();
        categories.deleteAll();

        trainerId = UUID.randomUUID();
        otherTrainerId = UUID.randomUUID();
        learnerId = UUID.randomUUID();
        adminId = UUID.randomUUID();

        Category category = categories.save(new Category("Java", null));

        Course draft = new Course("Draft Course", "Not published yet");
        draft.setCategory(category);
        draft.setTrainerId(trainerId);
        draftCourseId = courses.saveAndFlush(draft).getId();

        Course published = new Course("Published Course", "Open to learners");
        published.setCategory(category);
        published.setTrainerId(trainerId);
        published.publish(LocalDateTime.now(ZoneOffset.UTC));
        publishedCourseId = courses.saveAndFlush(published).getId();

        stubToken("trainer-token", trainerId, List.of("TRAINER"));
        stubToken("other-trainer-token", otherTrainerId, List.of("TRAINER"));
        stubToken("learner-token", learnerId, List.of("LEARNER"));
        stubToken("admin-token", adminId, List.of("ADMIN"));
        when(jwtDecoder.decode("invalid-token")).thenThrow(new BadJwtException("Invalid JWT"));
    }

    private void stubToken(String tokenValue, UUID subject, List<String> roles) {
        Instant now = Instant.now();
        Jwt jwt = Jwt.withTokenValue(tokenValue)
                .header("alg", "RS256")
                .issuer("lms-identity-service")
                .audience(List.of("lms-api"))
                .subject(subject.toString())
                .issuedAt(now.minusSeconds(30))
                .expiresAt(now.plusSeconds(300))
                .claim("status", "ACTIVE")
                .claim("roles", roles)
                .build();
        when(jwtDecoder.decode(tokenValue)).thenReturn(jwt);
    }

    @Test
    void rejectsMissingOrInvalidBearerTokenEvenWithSpoofedGatewayHeaders() throws Exception {
        mvc.perform(get(URL + "/{id}", publishedCourseId)
                        .header("X-User-Id", adminId.toString())
                        .header("X-User-Roles", "ADMIN"))
                .andExpect(status().isUnauthorized());

        mvc.perform(get(URL + "/{id}", publishedCourseId)
                        .header("Authorization", "Bearer invalid-token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void publishedCourseIsReadableByLearnerTrainerAndAdmin() throws Exception {
        mvc.perform(get(URL + "/{id}", publishedCourseId)
                        .header("Authorization", "Bearer learner-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(publishedCourseId.toString()))
                .andExpect(jsonPath("$.trainerId").value(trainerId.toString()))
                .andExpect(jsonPath("$.status").value("PUBLISHED"));

        mvc.perform(get(URL + "/{id}", publishedCourseId)
                        .header("Authorization", "Bearer other-trainer-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(publishedCourseId.toString()));
    }

    @Test
    void draftCourseIsVisibleOnlyToOwningTrainerAndAdmin() throws Exception {
        mvc.perform(get(URL + "/{id}", draftCourseId)
                        .header("Authorization", "Bearer trainer-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(draftCourseId.toString()))
                .andExpect(jsonPath("$.trainerId").value(trainerId.toString()))
                .andExpect(jsonPath("$.status").value("DRAFT"));

        mvc.perform(get(URL + "/{id}", draftCourseId)
                        .header("Authorization", "Bearer admin-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(draftCourseId.toString()));

        mvc.perform(get(URL + "/{id}", draftCourseId)
                        .header("Authorization", "Bearer learner-token"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mvc.perform(get(URL + "/{id}", draftCourseId)
                        .header("Authorization", "Bearer other-trainer-token"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_COURSE_OWNER"));
    }

    @Test
    void unknownCourseReturnsNotFoundAndLearnerCannotCreate() throws Exception {
        mvc.perform(get(URL + "/{id}", UUID.randomUUID())
                        .header("Authorization", "Bearer admin-token"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("COURSE_NOT_FOUND"));

        mvc.perform(post(URL)
                        .header("Authorization", "Bearer learner-token")
                        .contentType("application/json")
                        .content("{\"title\":\"Blocked\",\"description\":\"No access\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }
}