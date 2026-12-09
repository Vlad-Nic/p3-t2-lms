package com.revature.p2.team.lms.course.controller;

import com.jayway.jsonpath.JsonPath;
import com.revature.p2.team.lms.common.logging.TraceIdFilter;
import com.revature.p2.team.lms.common.security.AuthenticatedUser;
import com.revature.p2.team.lms.common.security.JwtService;
import com.revature.p2.team.lms.common.security.RoleName;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.util.Set;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// End-to-end tests for the Step 19 write endpoints: real Spring context, real
// JWT security and @PreAuthorize, Flyway tables on H2. Each test runs in a
// transaction that is rolled back, so nothing leaks into other tests.
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CourseManagementControllerTest {

    @Autowired private WebApplicationContext context;
    @Autowired private TraceIdFilter traceIdFilter;
    @Autowired private JwtService jwtService;
    @Autowired private JdbcTemplate jdbcTemplate;

    private MockMvc mvc;
    private Long trainerId;
    private Long otherTrainerId;
    private Long categoryId;
    private String trainerToken;
    private String otherTrainerToken;
    private String learnerToken;
    private String adminToken;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(traceIdFilter)
                .apply(springSecurity())
                .build();

        // Real users with real roles, because assigning a trainer asks M1's
        // IdentityService whether the user is an active TRAINER.
        trainerId = insertUser("manage.trainer@lms.test", "Tina", "Turner", "TRAINER");
        otherTrainerId = insertUser("manage.other@lms.test", "Omar", "Ortiz", "TRAINER");
        Long learnerId = insertUser("manage.learner@lms.test", "Liam", "Lopez", "LEARNER");
        Long adminId = insertUser("manage.admin@lms.test", "Ada", "Admin", "ADMIN");

        trainerToken = token(trainerId, "manage.trainer@lms.test", RoleName.TRAINER);
        otherTrainerToken = token(otherTrainerId, "manage.other@lms.test", RoleName.TRAINER);
        learnerToken = token(learnerId, "manage.learner@lms.test", RoleName.LEARNER);
        adminToken = token(adminId, "manage.admin@lms.test", RoleName.ADMIN);

        jdbcTemplate.update("INSERT INTO course_categories (name) VALUES ('Manage Test Category')");
        categoryId = jdbcTemplate.queryForObject(
                "SELECT id FROM course_categories WHERE name = 'Manage Test Category'", Long.class);
    }

    // ---------- helpers ----------

    private Long insertUser(String email, String first, String last, String role) {
        jdbcTemplate.update("INSERT INTO users (email, password_hash, first_name, last_name) VALUES (?, 'hash', ?, ?)",
                email, first, last);
        Long id = jdbcTemplate.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, email);
        Long roleId = jdbcTemplate.queryForObject("SELECT id FROM roles WHERE name = ?", Long.class, role);
        jdbcTemplate.update("INSERT INTO user_roles (user_id, role_id) VALUES (?, ?)", id, roleId);
        return id;
    }

    private String token(Long id, String email, RoleName role) {
        return jwtService.issue(new AuthenticatedUser(id, email, Set.of(role)));
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String token, String json) throws Exception {
        request.header("Authorization", "Bearer " + token);
        if (json != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        return mvc.perform(request);
    }

    // Creates a course as the main trainer and returns its id.
    private Long createCourse(String json) throws Exception {
        String body = send(post("/api/v1/courses"), trainerToken, json)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private Long readyCourse(String title) throws Exception {
        return createCourse("{\"title\":\"" + title + "\",\"description\":\"About it\",\"categoryId\":"
                + categoryId + ",\"objectives\":[\"Learn one thing\"]}");
    }

    // ---------- creating ----------

    @Test
    void trainerCreatesADraftThatBelongsToThem() throws Exception {
        send(post("/api/v1/courses"), trainerToken,
                "{\"title\":\" Spring Data \",\"description\":\"JPA\",\"categoryId\":" + categoryId
                        + ",\"objectives\":[\"Map entities\",\"Write queries\"]}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Spring Data"))
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.trainer.id").value(trainerId))
                .andExpect(jsonPath("$.trainer.displayName").value("Tina Turner"))
                .andExpect(jsonPath("$.category.name").value("Manage Test Category"))
                .andExpect(jsonPath("$.objectives[*].text", contains("Map entities", "Write queries")));
    }

    @Test
    void learnersCannotCreateCourses() throws Exception {
        send(post("/api/v1/courses"), learnerToken, "{\"title\":\"X\",\"description\":\"Y\"}")
                .andExpect(status().isForbidden());
    }

    @Test
    void aTrainerCannotCreateACourseForSomeoneElse() throws Exception {
        send(post("/api/v1/courses"), trainerToken,
                "{\"title\":\"X\",\"description\":\"Y\",\"trainerId\":" + otherTrainerId + "}")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_COURSE_OWNER"));
    }

    @Test
    void anAdminCanCreateACourseForATrainerOrWithoutOne() throws Exception {
        send(post("/api/v1/courses"), adminToken,
                "{\"title\":\"Admin made\",\"description\":\"Y\",\"trainerId\":" + otherTrainerId + "}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.trainer.displayName").value("Omar Ortiz"));
        send(post("/api/v1/courses"), adminToken, "{\"title\":\"No trainer\",\"description\":\"Y\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.trainer").doesNotExist());
    }

    @Test
    void invalidBodiesAreRejectedWithFieldErrors() throws Exception {
        send(post("/api/v1/courses"), trainerToken, "{\"title\":\"\",\"description\":\"Y\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("title"));
    }

    // ---------- lifecycle ----------

    @Test
    void publishListsWhatIsMissingThenSucceeds() throws Exception {
        Long id = createCourse("{\"title\":\"Half done\",\"description\":\"Y\"}");

        send(patch("/api/v1/courses/{id}/publish", id), trainerToken, null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("COURSE_NOT_READY"))
                .andExpect(jsonPath("$.message", containsString("an active category")));

        send(put("/api/v1/courses/{id}", id), trainerToken,
                "{\"title\":\"Now done\",\"description\":\"Better\",\"categoryId\":" + categoryId + "}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Now done"));
        send(post("/api/v1/courses/{id}/objectives", id), trainerToken, "{\"text\":\"Ship it\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.objectives[0].position").value(1));

        send(patch("/api/v1/courses/{id}/publish", id), trainerToken, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PUBLISHED"));
    }

    @Test
    void aPublishedCourseMustBeArchivedBeforeItIsDeleted() throws Exception {
        Long id = readyCourse("Lifecycle");
        send(patch("/api/v1/courses/{id}/publish", id), trainerToken, null).andExpect(status().isOk());

        send(delete("/api/v1/courses/{id}", id), trainerToken, null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("COURSE_PUBLISHED"));

        send(patch("/api/v1/courses/{id}/archive", id), trainerToken, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ARCHIVED"));
        send(delete("/api/v1/courses/{id}", id), trainerToken, null).andExpect(status().isNoContent());
        send(get("/api/v1/courses/{id}", id), trainerToken, null).andExpect(status().isNotFound());
    }

    @Test
    void anotherTrainerCannotChangeTheCourseButAnAdminCan() throws Exception {
        Long id = readyCourse("Owned");

        send(patch("/api/v1/courses/{id}/publish", id), otherTrainerToken, null)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_COURSE_OWNER"));
        send(patch("/api/v1/courses/{id}/publish", id), adminToken, null)
                .andExpect(status().isOk());
    }

    @Test
    void changingAMissingCourseIsNotFound() throws Exception {
        send(patch("/api/v1/courses/{id}/archive", 987654L), adminToken, null)
                .andExpect(status().isNotFound());
    }

    // ---------- objectives, prerequisites, trainer ----------

    @Test
    void removingAnObjectiveRenumbersTheRest() throws Exception {
        String body = send(post("/api/v1/courses"), trainerToken,
                "{\"title\":\"Objectives\",\"description\":\"Y\",\"objectives\":[\"One\",\"Two\",\"Three\"]}")
                .andReturn().getResponse().getContentAsString();
        Long id = ((Number) JsonPath.read(body, "$.id")).longValue();
        Long firstObjective = ((Number) JsonPath.read(body, "$.objectives[0].id")).longValue();

        send(delete("/api/v1/courses/{id}/objectives/{objectiveId}", id, firstObjective), trainerToken, null)
                .andExpect(status().isNoContent());

        send(get("/api/v1/courses/{id}", id), trainerToken, null)
                .andExpect(jsonPath("$.objectives[*].text", contains("Two", "Three")))
                .andExpect(jsonPath("$.objectives[*].position", contains(1, 2)));
    }

    @Test
    void prerequisitesCanBeAddedAndRemovedButNotInALoop() throws Exception {
        Long basics = readyCourse("Basics");
        Long advanced = readyCourse("Advanced");

        send(post("/api/v1/courses/{id}/prerequisites", advanced), trainerToken,
                "{\"prerequisiteId\":" + basics + "}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.prerequisites[0].title").value("Basics"));
        send(post("/api/v1/courses/{id}/prerequisites", basics), trainerToken,
                "{\"prerequisiteId\":" + advanced + "}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PREREQUISITE_CYCLE"));

        send(delete("/api/v1/courses/{id}/prerequisites/{p}", advanced, basics), trainerToken, null)
                .andExpect(status().isNoContent());
        send(get("/api/v1/courses/{id}", advanced), trainerToken, null)
                .andExpect(jsonPath("$.prerequisites", empty()));
    }

    @Test
    void onlyAnAdminCanChangeTheTrainer() throws Exception {
        Long id = readyCourse("Handover");
        String json = "{\"trainerId\":" + otherTrainerId + "}";

        send(put("/api/v1/courses/{id}/trainer", id), trainerToken, json).andExpect(status().isForbidden());
        send(put("/api/v1/courses/{id}/trainer", id), adminToken, json)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trainer.id").value(otherTrainerId));
    }

    // ---------- manage list ----------

    @Test
    void theManageListShowsATrainerOnlyTheirOwnCoursesInEveryStatus() throws Exception {
        Long published = readyCourse("Mine published");
        send(patch("/api/v1/courses/{id}/publish", published), trainerToken, null).andExpect(status().isOk());
        createCourse("{\"title\":\"Mine draft\",\"description\":\"Y\"}");
        send(post("/api/v1/courses"), adminToken,
                "{\"title\":\"Not mine\",\"description\":\"Y\",\"trainerId\":" + otherTrainerId + "}");

        send(get("/api/v1/courses/manage?size=100"), trainerToken, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].title", contains("Mine draft", "Mine published")));
        send(get("/api/v1/courses/manage?size=100"), adminToken, null)
                .andExpect(jsonPath("$.items[?(@.title == 'Not mine')]").isNotEmpty());
        send(get("/api/v1/courses/manage"), learnerToken, null).andExpect(status().isForbidden());
    }

    // ---------- categories ----------

    @Test
    void anAdminManagesCategoriesAndLearnersCannot() throws Exception {
        send(post("/api/v1/categories"), learnerToken, "{\"name\":\"Nope\"}").andExpect(status().isForbidden());

        String body = send(post("/api/v1/categories"), adminToken, "{\"name\":\" Data Science \"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Data Science"))
                .andReturn().getResponse().getContentAsString();
        Long id = ((Number) JsonPath.read(body, "$.id")).longValue();

        send(post("/api/v1/categories"), adminToken, "{\"name\":\"data science\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CATEGORY_EXISTS"));
        send(put("/api/v1/categories/{id}", id), adminToken, "{\"name\":\"AI\",\"description\":\"Models\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("AI"));
        send(delete("/api/v1/categories/{id}", id), adminToken, null).andExpect(status().isNoContent());
        send(post("/api/v1/categories"), adminToken, "{\"name\":\"AI\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(id));
    }

    @Test
    void aCategoryInUseCannotBeDeleted() throws Exception {
        readyCourse("Uses the category");

        send(delete("/api/v1/categories/{id}", categoryId), adminToken, null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CATEGORY_IN_USE"));
    }
}
