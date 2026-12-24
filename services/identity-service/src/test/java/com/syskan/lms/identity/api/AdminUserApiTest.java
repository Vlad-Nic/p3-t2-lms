package com.syskan.lms.identity.api;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.syskan.lms.identity.domain.RoleName;
import com.syskan.lms.identity.domain.User;
import com.syskan.lms.identity.infrastructure.RoleRepository;
import com.syskan.lms.identity.infrastructure.UserRepository;
import com.syskan.lms.identity.support.MySqlTestBase;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

// /api/v1/admin/users through the real security chain, real tokens and MySQL.
@SpringBootTest
class AdminUserApiTest extends MySqlTestBase {

    private static final String PASSWORD = "s3cret-pass";
    private static final String USERS = "/api/v1/admin/users";

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private UserRepository users;

    @Autowired
    private RoleRepository roles;

    @Autowired
    private PasswordEncoder passwords;

    private MockMvc mvc;
    private User admin;
    private User trainer;
    private User learner;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        cleanTables();
        admin = save("admin@example.com", "Alice", "Admin", RoleName.ADMIN);
        trainer = save("trainer@example.com", "Tina", "Turner", RoleName.TRAINER);
        learner = save("learner@example.com", "Leo", "Lane", RoleName.LEARNER);
    }

    // Every test class shares one MySQL container, so empty the tables before and after.
    @AfterEach
    void cleanTables() {
        jdbc.update("DELETE FROM user_roles");
        jdbc.update("DELETE FROM users");
    }

    @Test
    void adminListsUsersInThePageShapeThePageReads() throws Exception {
        mvc.perform(as("admin@example.com", get(USERS)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(3))
                .andExpect(jsonPath("$.items[0].email").value("admin@example.com"))
                .andExpect(jsonPath("$.items[0].active").value(true))
                .andExpect(jsonPath("$.items[0].roles[0]").value("ADMIN"))
                .andExpect(jsonPath("$.items[0].passwordHash").doesNotExist())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalItems").value(3))
                .andExpect(jsonPath("$.totalPages").value(1));
    }

    @Test
    void searchMatchesEmailOrNamesAndPagingIsClamped() throws Exception {
        mvc.perform(as("admin@example.com", get(USERS).param("search", "  TINA ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].email").value("trainer@example.com"));

        mvc.perform(as("admin@example.com", get(USERS).param("page", "-3").param("size", "500")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(100));
    }

    @Test
    void onlyAdminsGetIn() throws Exception {
        mvc.perform(get(USERS)).andExpect(status().isUnauthorized());
        mvc.perform(as("trainer@example.com", get(USERS)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mvc.perform(as("learner@example.com", json(patch(USERS + "/" + trainer.getId() + "/status"),
                        "{\"active\":false}")))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminDeactivatesAndReactivatesAUser() throws Exception {
        String token = token("admin@example.com");

        mvc.perform(bearer(token, json(patch(USERS + "/" + learner.getId() + "/status"), "{\"active\":false}")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false))
                .andExpect(jsonPath("$.status").value("INACTIVE"));
        login("learner@example.com")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_INACTIVE"));

        mvc.perform(bearer(token, json(patch(USERS + "/" + learner.getId() + "/status"), "{\"active\":true}")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true));
        login("learner@example.com").andExpect(status().isOk());
    }

    @Test
    void adminChangesRoles() throws Exception {
        mvc.perform(as("admin@example.com", json(put(USERS + "/" + learner.getId() + "/roles"),
                        "{\"roles\":[\"TRAINER\",\"LEARNER\"]}")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles", containsInAnyOrder("TRAINER", "LEARNER")));

        // The next login carries the new roles.
        login("learner@example.com")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.roles", containsInAnyOrder("TRAINER", "LEARNER")));
    }

    @Test
    void anAdminCannotLockThemselvesOut() throws Exception {
        String token = token("admin@example.com");

        mvc.perform(bearer(token, json(patch(USERS + "/" + admin.getId() + "/status"), "{\"active\":false}")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CANNOT_DEACTIVATE_SELF"));
        mvc.perform(bearer(token, json(put(USERS + "/" + admin.getId() + "/roles"), "{\"roles\":[\"TRAINER\"]}")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CANNOT_REMOVE_OWN_ADMIN"));
    }

    @Test
    void badRequestsAndUnknownUsersAreRefused() throws Exception {
        String token = token("admin@example.com");
        String trainerRoles = USERS + "/" + trainer.getId() + "/roles";

        mvc.perform(bearer(token, json(put(trainerRoles), "{\"roles\":[]}")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ROLES_REQUIRED"));
        mvc.perform(bearer(token, json(put(trainerRoles), "{\"roles\":[\"BOSS\"]}")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
        mvc.perform(bearer(token, json(put(trainerRoles), "{}")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        mvc.perform(bearer(token, json(patch(USERS + "/" + trainer.getId() + "/status"), "{}")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        mvc.perform(bearer(token, json(patch(USERS + "/" + UUID.randomUUID() + "/status"), "{\"active\":true}")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("USER_NOT_FOUND"));
    }

    private User save(String email, String firstName, String lastName, RoleName role) {
        User user = User.registerLearner(email, passwords.encode(PASSWORD), firstName, lastName,
                roles.findByName(RoleName.LEARNER).orElseThrow());
        user.replaceRoles(roles.findByNameIn(List.of(role)), null);
        return users.saveAndFlush(user);
    }

    private org.springframework.test.web.servlet.ResultActions login(String email) throws Exception {
        return mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, PASSWORD)));
    }

    private String token(String email) throws Exception {
        String body = login(email).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.accessToken");
    }

    private MockHttpServletRequestBuilder as(String email, MockHttpServletRequestBuilder request) throws Exception {
        return bearer(token(email), request);
    }

    private static MockHttpServletRequestBuilder bearer(String token, MockHttpServletRequestBuilder request) {
        return request.header("Authorization", "Bearer " + token);
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }
}
