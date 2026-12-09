package com.revature.p2.team.lms.identity.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.revature.p2.team.lms.common.logging.TraceIdFilter;
import com.revature.p2.team.lms.common.security.AuthenticatedUser;
import com.revature.p2.team.lms.common.security.JwtService;
import com.revature.p2.team.lms.common.security.RoleName;
import com.revature.p2.team.lms.identity.model.User;
import com.revature.p2.team.lms.identity.model.UserRole;
import com.revature.p2.team.lms.identity.repository.RoleRepository;
import com.revature.p2.team.lms.identity.repository.UserRepository;
import com.revature.p2.team.lms.identity.repository.UserRoleRepository;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

/**
 * Admin user management through the real security chain, services and H2 tables.
 * Test users have "umtest" in their email so searches ignore rows from other tests.
 * Each test rolls back.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AdminUserControllerTest {

    private static final String URL = "/api/v1/admin/users";
    private static final String PASSWORD = "Password123!";

    @Autowired private WebApplicationContext context;
    @Autowired private TraceIdFilter traceIdFilter;
    @Autowired private JwtService jwtService;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRoleRepository userRoleRepository;

    private MockMvc mvc;
    private User admin;
    private User trainer;
    private User learner;
    private String adminToken;
    private String learnerToken;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(traceIdFilter)
                .apply(springSecurity())
                .build();
        admin = createUser("um.admin@umtest.dev", "Ada", "Admin", RoleName.ADMIN);
        trainer = createUser("um.trainer@umtest.dev", "Zelda", "Trainer", RoleName.TRAINER);
        learner = createUser("um.learner@umtest.dev", "Leo", "Learner", RoleName.LEARNER);
        adminToken = token(admin, RoleName.ADMIN);
        learnerToken = token(learner, RoleName.LEARNER);
    }

    private User createUser(String email, String firstName, String lastName, RoleName role) {
        User user = userRepository.save(new User(email, passwordEncoder.encode(PASSWORD), firstName, lastName));
        userRoleRepository.save(new UserRole(user, roleRepository.findByName(role).orElseThrow()));
        return user;
    }

    private String token(User user, RoleName role) {
        return jwtService.issue(new AuthenticatedUser(user.getId(), user.getEmail(), Set.of(role)));
    }

    private ResultActions getAs(String token, String url) throws Exception {
        return mvc.perform(get(url).header("Authorization", "Bearer " + token));
    }

    private ResultActions setStatus(Long userId, String json) throws Exception {
        return mvc.perform(patch(URL + "/{id}/status", userId)
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    private ResultActions setRoles(Long userId, String json) throws Exception {
        return mvc.perform(put(URL + "/{id}/roles", userId)
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    private ResultActions login(String email) throws Exception {
        return mvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, PASSWORD)));
    }

    // ---- access rules ----

    @Test
    void nonAdminsAreRejected() throws Exception {
        getAs(learnerToken, URL).andExpect(status().isForbidden());
        mvc.perform(get(URL)).andExpect(status().isUnauthorized());
        mvc.perform(patch(URL + "/{id}/status", learner.getId())
                        .header("Authorization", "Bearer " + learnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isForbidden());
    }

    // ---- list and search ----

    @Test
    void adminListsUsersWithRolesStatusAndNoPassword() throws Exception {
        getAs(adminToken, URL + "?search=umtest")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(3))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.items[0].email").value("um.admin@umtest.dev"))
                .andExpect(jsonPath("$.items[0].roles", contains("ADMIN")))
                .andExpect(jsonPath("$.items[0].active").value(true))
                .andExpect(jsonPath("$.items[0].createdAt").exists())
                .andExpect(jsonPath("$.items[2].roles", contains("LEARNER")))
                .andExpect(jsonPath("$.items[0]", not(hasKey("passwordHash"))));
    }

    @Test
    void searchMatchesNamesIgnoringCase() throws Exception {
        getAs(adminToken, URL + "?search=ZELDA")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].email").value("um.trainer@umtest.dev"));
        getAs(adminToken, URL + "?search=no-such-person-xyz")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(0))
                .andExpect(jsonPath("$.items.length()").value(0));
    }

    @Test
    void pagingIsSortedByIdAndKeptInSafeLimits() throws Exception {
        getAs(adminToken, URL + "?search=umtest&size=1&page=1")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].email").value("um.trainer@umtest.dev"))
                .andExpect(jsonPath("$.totalPages").value(3));
        getAs(adminToken, URL + "?size=1000&page=-4")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(100))
                .andExpect(jsonPath("$.page").value(0));
        mvc.perform(get(URL).param("search", "   ").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(greaterThanOrEqualTo(3)));
    }

    @Test
    void getOneUserOr404() throws Exception {
        getAs(adminToken, URL + "/" + trainer.getId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Zelda"))
                .andExpect(jsonPath("$.roles", contains("TRAINER")));
        getAs(adminToken, URL + "/999999")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    // ---- status ----

    @Test
    void deactivatedUserCannotLogInUntilReactivated() throws Exception {
        setStatus(learner.getId(), "{\"active\":false}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
        assertThat(userRepository.findById(learner.getId()).orElseThrow().getModifiedBy())
                .isEqualTo("um.admin@umtest.dev");
        login("um.learner@umtest.dev")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_INACTIVE"));

        setStatus(learner.getId(), "{\"active\":true}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true));
        login("um.learner@umtest.dev").andExpect(status().isOk());
    }

    @Test
    void settingTheSameStatusAgainChangesNothing() throws Exception {
        setStatus(trainer.getId(), "{\"active\":true}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true));
        assertThat(userRepository.findById(trainer.getId()).orElseThrow().getModifiedBy()).isEqualTo("system");
    }

    @Test
    void adminCannotDeactivateThemselves() throws Exception {
        setStatus(admin.getId(), "{\"active\":false}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CANNOT_DEACTIVATE_SELF"));
        setStatus(admin.getId(), "{\"active\":true}").andExpect(status().isOk());
    }

    @Test
    void statusNeedsAValueAndAKnownUser() throws Exception {
        setStatus(learner.getId(), "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        setStatus(999_999L, "{\"active\":false}").andExpect(status().isNotFound());
    }

    // ---- roles ----

    @Test
    void rolesAreReplacedAndOldRowsReused() throws Exception {
        setRoles(learner.getId(), "{\"roles\":[\"LEARNER\",\"TRAINER\"]}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles", contains("TRAINER", "LEARNER")));
        setRoles(learner.getId(), "{\"roles\":[\"LEARNER\"]}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles", contains("LEARNER")));
        setRoles(learner.getId(), "{\"roles\":[\"TRAINER\"]}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles", contains("TRAINER")));

        // Turning a role back on reuses its row instead of inserting a duplicate.
        assertThat(userRoleRepository.findByUser_Id(learner.getId())).hasSize(2);
        assertThat(userRoleRepository.findByUser_Id(learner.getId()))
                .allMatch(link -> link.getModifiedBy().equals("um.admin@umtest.dev"));
    }

    @Test
    void newRolesShowUpOnTheNextLogin() throws Exception {
        setRoles(trainer.getId(), "{\"roles\":[\"ADMIN\",\"TRAINER\"]}").andExpect(status().isOk());
        login("um.trainer@umtest.dev")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.roles", containsInAnyOrder("ADMIN", "TRAINER")));
    }

    @Test
    void adminCannotRemoveTheirOwnAdminRole() throws Exception {
        setRoles(admin.getId(), "{\"roles\":[\"TRAINER\"]}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CANNOT_REMOVE_OWN_ADMIN"));
        setRoles(admin.getId(), "{\"roles\":[\"ADMIN\",\"TRAINER\"]}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles", contains("ADMIN", "TRAINER")));
    }

    @Test
    void rolesMustBeAKnownNonEmptySet() throws Exception {
        setRoles(learner.getId(), "{\"roles\":[]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        setRoles(learner.getId(), "{\"roles\":[\"SUPERUSER\"]}")
                .andExpect(status().isBadRequest());
        setRoles(999_999L, "{\"roles\":[\"LEARNER\"]}").andExpect(status().isNotFound());
    }
}
