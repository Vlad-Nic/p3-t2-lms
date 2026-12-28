package com.syskan.lms.course.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.syskan.lms.course.domain.Category;
import com.syskan.lms.course.domain.Course;
import com.syskan.lms.course.infrastructure.CategoryRepository;
import com.syskan.lms.course.infrastructure.CourseRepository;
import com.syskan.lms.course.support.MySqlTestBase;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

// DELETE for courses and categories with the real security filter chain and MySQL.
@SpringBootTest
class CourseAndCategoryDeleteApiTest extends MySqlTestBase {
    private static final String COURSES = "/api/v1/courses/";
    private static final String CATEGORIES = "/api/v1/categories/";

    @Autowired WebApplicationContext context;
    @Autowired CourseRepository courses;
    @Autowired CategoryRepository categories;
    @Autowired JdbcTemplate jdbc;
    @MockitoBean JwtDecoder jwtDecoder;

    private MockMvc mvc;
    private final UUID trainerId = UUID.randomUUID();

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        courses.deleteAll();
        categories.deleteAll();
        stubToken("trainer", trainerId, "TRAINER");
        stubToken("other", UUID.randomUUID(), "TRAINER");
        stubToken("admin", UUID.randomUUID(), "ADMIN");
        stubToken("learner", UUID.randomUUID(), "LEARNER");
    }

    private void stubToken(String value, UUID subject, String role) {
        when(jwtDecoder.decode(value)).thenReturn(Jwt.withTokenValue(value)
                .header("alg", "RS256")
                .subject(subject.toString())
                .expiresAt(Instant.now().plusSeconds(300))
                .claim("roles", List.of(role))
                .build());
    }

    private static MockHttpServletRequestBuilder as(String token, MockHttpServletRequestBuilder request) {
        return request.header("Authorization", "Bearer " + token);
    }

    private Course draft(Category category) {
        Course course = new Course("Draft", "description");
        course.setTrainerId(trainerId);
        course.setCategory(category);
        return courses.saveAndFlush(course);
    }

    @Test
    void ownerDeletesADraftAndItDisappearsButTheRowStays() throws Exception {
        Category java = categories.saveAndFlush(new Category("Java", null));
        UUID id = draft(java).getId();

        mvc.perform(as("trainer", delete(COURSES + id))).andExpect(status().isNoContent());

        mvc.perform(as("admin", get(COURSES + id))).andExpect(status().isNotFound());
        mvc.perform(as("trainer", get(COURSES + "manage"))).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(as("trainer", delete(COURSES + id))).andExpect(status().isNotFound());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM courses WHERE id = ? AND deleted_at IS NOT NULL",
                Integer.class, id.toString())).isEqualTo(1);
        // The deleted course no longer holds on to its category.
        mvc.perform(as("admin", delete(CATEGORIES + java.getId()))).andExpect(status().isNoContent());
    }

    @Test
    void publishedCoursesMustBeArchivedFirst() throws Exception {
        Course course = draft(categories.saveAndFlush(new Category("Java", null)));
        course.publish(LocalDateTime.now());
        course = courses.saveAndFlush(course);

        mvc.perform(as("admin", delete(COURSES + course.getId())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("COURSE_PUBLISHED"));

        course.archive();
        courses.saveAndFlush(course);
        mvc.perform(as("admin", delete(COURSES + course.getId()))).andExpect(status().isNoContent());
    }

    @Test
    void onlyTheOwnerOrAnAdminMayDeleteACourse() throws Exception {
        UUID id = draft(null).getId();

        mvc.perform(delete(COURSES + id)).andExpect(status().isUnauthorized());
        mvc.perform(as("learner", delete(COURSES + id))).andExpect(status().isForbidden());
        mvc.perform(as("other", delete(COURSES + id))).andExpect(status().isForbidden());
        assertThat(courses.findById(id)).isPresent();
    }

    @Test
    void onlyAnAdminDeletesAnUnusedCategory() throws Exception {
        Category java = categories.saveAndFlush(new Category("Java", null));
        draft(java);

        mvc.perform(as("trainer", delete(CATEGORIES + java.getId()))).andExpect(status().isForbidden());
        mvc.perform(as("admin", delete(CATEGORIES + java.getId())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CATEGORY_IN_USE"));
        mvc.perform(as("admin", delete(CATEGORIES + UUID.randomUUID())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CATEGORY_NOT_FOUND"));
    }
}
