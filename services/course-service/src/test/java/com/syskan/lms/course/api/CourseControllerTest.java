package com.syskan.lms.course.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.syskan.lms.course.domain.Category;
import com.syskan.lms.course.infrastructure.CategoryRepository;
import com.syskan.lms.course.infrastructure.CourseRepository;
import com.syskan.lms.course.support.MySqlTestBase;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

// Simulate the gateway only here. Real MVC, service, transactions and MySQL, no mocked repositories.
@SpringBootTest(properties = "course.trust-gateway=true")
class CourseControllerTest extends MySqlTestBase {
    private static final String URL = "/api/v1/courses";
    private static final String USER = "X-User-Id";
    private static final String ROLES = "X-User-Roles";
    private final UUID trainer = UUID.randomUUID();
    @Autowired WebApplicationContext context;
    @Autowired CourseRepository courses;
    @Autowired CategoryRepository categories;
    private MockMvc mvc;
    private UUID category;

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        courses.deleteAll();
        categories.deleteAll();
        category = categories.save(new Category("Java", null)).getId();
    }

    private MockHttpServletRequestBuilder owner(MockHttpServletRequestBuilder request) {
        return request.header(USER, trainer).header(ROLES, "LEARNER, TRAINER");
    }

    private String body(String title) {
        return """
                {"title":"%s","description":"Basics","categoryId":"%s","level":"BEGINNER","version":0}
                """.formatted(title, category);
    }

    private UUID create(String title) throws Exception {
        mvc.perform(owner(post(URL)).contentType("application/json").content(body(title)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.trainerId").value(trainer.toString()));
        return courses.findAll().stream().filter(c -> title.equals(c.getTitle())).findFirst().orElseThrow().getId();
    }

    private void publish(UUID id) throws Exception {
        mvc.perform(owner(patch(URL + "/{id}/publish", id))).andExpect(status().isOk())
                .andExpect(jsonPath("$.publishedAt").isNotEmpty());
    }

    @Test
    void editChecksVersionAndMissingCategory() throws Exception {
        UUID id = create("Intro");
        String edit = body("Updated");
        category = UUID.randomUUID();
        mvc.perform(owner(put(URL + "/" + id)).contentType("application/json").content(body("Unknown")))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("CATEGORY_NOT_FOUND"));
        mvc.perform(owner(put(URL + "/" + id)).contentType("application/json").content(edit))
                .andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Updated"))
                .andExpect(jsonPath("$.version").value(1));
        mvc.perform(owner(put(URL + "/" + id)).contentType("application/json").content(edit))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CONCURRENT_UPDATE"));
    }

    @Test
    void searchPagesOnlyPublishedCoursesAndTreatsWildcardsLiterally() throws Exception {
        create("Java draft");
        publish(create("Java 100%"));
        publish(create("Java 2"));
        publish(create("Other"));
        mvc.perform(owner(get(URL)).param("q", "java").param("size", "1").param("page", "1")
                        .param("sort", "title,desc").param("categoryId", category.toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].title").value("Java 100%"))
                .andExpect(jsonPath("$.content[0].categoryName").value("Java"));
        mvc.perform(owner(get(URL)).param("q", "%")).andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(owner(get(URL)).param("categoryId", UUID.randomUUID().toString()))
                .andExpect(jsonPath("$.content").isEmpty());
    }

    @Test
    void archiveRemovesCourseFromCatalogueAndCannotRepeat() throws Exception {
        UUID id = create("Intro");
        publish(id);
        String path = URL + "/" + id + "/archive";
        mvc.perform(patch(path).header(USER, UUID.randomUUID()).header(ROLES, "ADMIN"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ARCHIVED"));
        mvc.perform(owner(get(URL))).andExpect(jsonPath("$.content").isEmpty());
        mvc.perform(owner(patch(path))).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATUS"));
    }

    @Test
    void rejectsMissingIdentityLearnerAndOtherTrainer() throws Exception {
        mvc.perform(get(URL)).andExpect(status().isUnauthorized());
        mvc.perform(get(URL).header(USER, trainer).header(ROLES, "UNKNOWN")).andExpect(status().isForbidden());
        mvc.perform(get(URL).header(USER, trainer).header(ROLES, "LEARNER")).andExpect(status().isOk());
        mvc.perform(post(URL).header(USER, trainer).header(ROLES, "LEARNER")
                .contentType("application/json").content(body("Intro"))).andExpect(status().isForbidden());
        UUID id = create("Mine");
        mvc.perform(patch(URL + "/{id}/publish", id).header(USER, UUID.randomUUID()).header(ROLES, "TRAINER"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("NOT_COURSE_OWNER"));
        assertThat(courses.findById(id).orElseThrow().getPublishedAt()).isNull();
    }

    @Test
    void trainerCannotAssignAnotherTrainerButAdminCan() throws Exception {
        String json = body("Intro").replace("\"version\":0", "\"trainerId\":\"" + trainer + "\"");
        mvc.perform(owner(post(URL)).contentType("application/json").content(json.replace(trainer.toString(), UUID.randomUUID().toString())))
                .andExpect(status().isForbidden());
        mvc.perform(post(URL).header(USER, UUID.randomUUID()).header(ROLES, "ADMIN")
                        .contentType("application/json").content(json))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.trainerId").value(trainer.toString()));
    }

    @Test
    void invalidBodiesAndIdentifiersHaveStructuredErrors() throws Exception {
        mvc.perform(owner(post(URL)).contentType("application/json").content(body(" ")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("title"))
                .andExpect(jsonPath("$.path").value(URL)).andExpect(jsonPath("$.traceId").isNotEmpty());
        mvc.perform(owner(post(URL)).contentType("application/json").content("{"))
                .andExpect(status().isBadRequest());
        mvc.perform(owner(put(URL + "/" + trainer)).contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(owner(patch(URL + "/bad/archive"))).andExpect(status().isBadRequest());
        mvc.perform(owner(patch(URL + "/{id}/publish", trainer))).andExpect(status().isNotFound());
        assertThat(courses.count()).isZero();
    }

    @Test
    void publishedCourseMustKeepItsCategory() throws Exception {
        UUID id = create("Java");
        publish(id);
        String edit = body("Updated").replace("\"version\":0", "\"version\":1");
        mvc.perform(owner(put(URL + "/" + id)).contentType("application/json")
                        .content(edit.replace("\"" + category + "\"", "null")))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("COURSE_NOT_READY"));
        mvc.perform(owner(put(URL + "/" + id)).contentType("application/json").content(edit))
                .andExpect(status().isOk()).andExpect(jsonPath("$.categoryId").value(category.toString()));
        mvc.perform(owner(get(URL)).param("sort", "publishedAt")).andExpect(status().isOk());
    }

    @Test
    void invalidIdentityAndMissingRolesAreRejected() throws Exception {
        mvc.perform(get(URL).header(USER, "invalid").header(ROLES, "ADMIN")).andExpect(status().isUnauthorized());
        mvc.perform(get(URL).header(USER, trainer)).andExpect(status().isForbidden());
    }

    @Test
    void validationKeepsTraceIdAndRejectsBlankDescription() throws Exception {
        try (var ignored = org.slf4j.MDC.putCloseable("traceId", "test-trace")) {
            mvc.perform(owner(post(URL)).contentType("application/json").content(body("Intro").replace("Basics", " ")))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.traceId").value("test-trace"))
                    .andExpect(jsonPath("$.fieldErrors[0].field").value("description"));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"page=-1", "page=2147483647", "size=0", "size=101", "sort=bad", "sort=title,up", "sort=title,asc,x"})
    void invalidPaginationIsRejected(String query) throws Exception {
        mvc.perform(owner(get(URL + "?" + query))).andExpect(status().isBadRequest());
    }
}
