package com.revature.p2.team.lms.course.controller;

import com.revature.p2.team.lms.common.logging.TraceIdFilter;
import com.revature.p2.team.lms.common.security.AuthenticatedUser;
import com.revature.p2.team.lms.common.security.JwtService;
import com.revature.p2.team.lms.common.security.RoleName;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.util.Set;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// End-to-end tests for the Step 17 read endpoints: real Spring context, real
// JWT security, Flyway tables on H2. Each test runs in a transaction that is
// rolled back, so the rows below never leak into other tests.
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CourseControllerTest {

    @Autowired private WebApplicationContext context;
    @Autowired private TraceIdFilter traceIdFilter;
    @Autowired private JwtService jwtService;
    @Autowired private JdbcTemplate jdbcTemplate;

    private MockMvc mvc;
    private Long trainerId;
    private Long javaCategory;
    private Long basicsId;
    private Long springId;
    private Long draftId;
    private String learnerToken;
    private String trainerToken;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(traceIdFilter)
                .apply(springSecurity())
                .build();

        trainerId = insertUser("course.trainer@lms.test", "Tina", "Turner");
        Long learnerId = insertUser("course.learner@lms.test", "Liam", "Lopez");
        learnerToken = jwtService.issue(new AuthenticatedUser(learnerId, "course.learner@lms.test", Set.of(RoleName.LEARNER)));
        trainerToken = jwtService.issue(new AuthenticatedUser(trainerId, "course.trainer@lms.test", Set.of(RoleName.TRAINER)));

        javaCategory = insertCategory("Java Test Category", true);
        Long cloudCategory = insertCategory("Cloud Test Category", true);
        insertCategory("Retired Test Category", false);

        basicsId = insertCourse("Java Basics", "Variables and loops", javaCategory, "PUBLISHED", true);
        springId = insertCourse("Spring REST", "Build APIs in Java", javaCategory, "PUBLISHED", true);
        insertCourse("AWS Intro", "Cloud deployment", cloudCategory, "PUBLISHED", true);
        draftId = insertCourse("Draft Course", "Not ready", javaCategory, "DRAFT", true);
        insertCourse("Deleted Java", "Soft-deleted", javaCategory, "PUBLISHED", false);

        jdbcTemplate.update("INSERT INTO course_objectives (course_id, position, objective_text) VALUES (?, 2, 'Use JPA'), (?, 1, 'Build a controller')",
                springId, springId);
        jdbcTemplate.update("INSERT INTO course_prerequisites (course_id, prerequisite_course_id) VALUES (?, ?)",
                springId, basicsId);
    }

    private Long insertUser(String email, String first, String last) {
        jdbcTemplate.update("INSERT INTO users (email, password_hash, first_name, last_name) VALUES (?, 'hash', ?, ?)",
                email, first, last);
        return jdbcTemplate.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, email);
    }

    private Long insertCategory(String name, boolean active) {
        jdbcTemplate.update("INSERT INTO course_categories (name, is_active) VALUES (?, ?)", name, active);
        return jdbcTemplate.queryForObject("SELECT id FROM course_categories WHERE name = ?", Long.class, name);
    }

    private Long insertCourse(String title, String description, Long categoryId, String status, boolean active) {
        jdbcTemplate.update("INSERT INTO courses (title, description, category_id, trainer_id, status, is_active) "
                + "VALUES (?, ?, ?, ?, ?, ?)", title, description, categoryId, trainerId, status, active);
        return jdbcTemplate.queryForObject("SELECT id FROM courses WHERE title = ?", Long.class, title);
    }

    private ResultActions getWith(String token, String url, Object... vars) throws Exception {
        var request = get(url, vars);
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        return mvc.perform(request);
    }

    @Test
    void catalogueRequiresALogin() throws Exception {
        getWith(null, "/api/v1/courses").andExpect(status().isUnauthorized());
    }

    @Test
    void catalogueListsOnlyActivePublishedCoursesInTitleOrder() throws Exception {
        getWith(learnerToken, "/api/v1/courses?size=100")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].title", contains("AWS Intro", "Java Basics", "Spring REST")))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(100))
                .andExpect(jsonPath("$.items[0].trainer.displayName").value("Tina Turner"))
                .andExpect(jsonPath("$.items[0].isActive").value(true));
    }

    @Test
    void catalogueFiltersByTextAndCategory() throws Exception {
        // "java" matches a title (Java Basics) and a description (Build APIs in Java).
        getWith(learnerToken, "/api/v1/courses?query=JAVA&categoryId={id}", javaCategory)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].title", contains("Java Basics", "Spring REST")))
                .andExpect(jsonPath("$.items[0].category.name").value("Java Test Category"));
    }

    @Test
    void cataloguePagesAreConsistent() throws Exception {
        getWith(learnerToken, "/api/v1/courses?page=1&size=2")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.totalPages").value(2));
    }

    @Test
    void badPagingIsABadRequest() throws Exception {
        getWith(learnerToken, "/api/v1/courses?size=500")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PAGE"));
        getWith(learnerToken, "/api/v1/courses?categoryId=abc")
                .andExpect(status().isBadRequest());
    }

    @Test
    void detailsShowObjectivesInOrderAndPrerequisites() throws Exception {
        getWith(learnerToken, "/api/v1/courses/{id}", springId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Spring REST"))
                .andExpect(jsonPath("$.objectives[*].text", contains("Build a controller", "Use JPA")))
                .andExpect(jsonPath("$.prerequisites[0].id").value(basicsId))
                .andExpect(jsonPath("$.prerequisites[0].title").value("Java Basics"))
                .andExpect(jsonPath("$.status").value("PUBLISHED"))
                .andExpect(jsonPath("$.createdAt").isString());
    }

    @Test
    void aDraftIsHiddenFromLearnersButVisibleToItsTrainer() throws Exception {
        getWith(learnerToken, "/api/v1/courses/{id}", draftId)
                .andExpect(status().isNotFound());
        getWith(trainerToken, "/api/v1/courses/{id}", draftId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DRAFT"));
    }

    @Test
    void unknownCourseIsNotFound() throws Exception {
        getWith(learnerToken, "/api/v1/courses/{id}", 987654L)
                .andExpect(status().isNotFound());
    }

    @Test
    void categoriesListOnlyActiveOnesAlphabetically() throws Exception {
        getWith(learnerToken, "/api/v1/categories?size=100")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].name", contains("Cloud Test Category", "Java Test Category")));
    }
}
