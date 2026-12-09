package com.revature.p2.team.lms.identity.controller;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.hasKey;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.revature.p2.team.lms.common.logging.TraceIdFilter;
import com.revature.p2.team.lms.common.security.AuthenticatedUser;
import com.revature.p2.team.lms.common.security.JwtService;
import com.revature.p2.team.lms.common.security.RoleName;
import java.util.Set;
import com.revature.p2.team.lms.identity.model.User;
import com.revature.p2.team.lms.identity.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

/**
 * Full stack: security filter chain + controllers + AuthService + H2 with the V2 tables.
 * Each test rolls back, so nothing leaks between tests.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AuthControllerTest {

    private static final String PASSWORD = "Password123!";

    @Autowired private WebApplicationContext context;
    @Autowired private TraceIdFilter traceIdFilter;
    @Autowired private UserRepository userRepository;
    @Autowired private JwtService jwtService;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(traceIdFilter)
                .apply(springSecurity())
                .build();
    }

    private ResultActions postJson(String url, String json) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static String registerJson(String email, String password) {
        return """
                {"firstName":" Ada ","lastName":"Lovelace","email":"%s","password":"%s"}
                """.formatted(email, password);
    }

    private static String loginJson(String email, String password) {
        return """
                {"email":"%s","password":"%s"}
                """.formatted(email, password);
    }

    private String loginToken(String email) throws Exception {
        String body = postJson("/api/v1/auth/login", loginJson(email, PASSWORD))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.accessToken");
    }

    @Test
    void registerCreatesLearnerAndHidesPassword() throws Exception {
        postJson("/api/v1/auth/register", registerJson("Ada@Example.com", PASSWORD))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.email").value("ada@example.com"))
                .andExpect(jsonPath("$.firstName").value("Ada"))
                .andExpect(jsonPath("$.roles[0]").value("LEARNER"))
                .andExpect(jsonPath("$", not(hasKey("password"))))
                .andExpect(jsonPath("$", not(hasKey("passwordHash"))));
    }

    @Test
    void duplicateEmailIs409EvenWithDifferentCase() throws Exception {
        postJson("/api/v1/auth/register", registerJson("dup@example.com", PASSWORD)).andExpect(status().isCreated());

        postJson("/api/v1/auth/register", registerJson("DUP@example.com", PASSWORD))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_ALREADY_REGISTERED"))
                .andExpect(jsonPath("$.traceId").exists());
    }

    @Test
    void invalidRegistrationIs400WithFieldErrors() throws Exception {
        postJson("/api/v1/auth/register", registerJson("not-an-email", "short"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("email")))
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("password")));
    }

    @Test
    void malformedJsonIs400() throws Exception {
        postJson("/api/v1/auth/register", "{not json")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    }

    @Test
    void registerThenLoginThenMe() throws Exception {
        postJson("/api/v1/auth/register", registerJson("flow@example.com", PASSWORD)).andExpect(status().isCreated());

        String body = postJson("/api/v1/auth/login", loginJson("FLOW@example.com", PASSWORD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").isNumber())
                .andExpect(jsonPath("$.user.email").value("flow@example.com"))
                .andExpect(jsonPath("$.user.roles", containsInAnyOrder("LEARNER")))
                .andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(body, "$.accessToken");

        mvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("flow@example.com"))
                .andExpect(jsonPath("$.roles[0]").value("LEARNER"));
    }

    @Test
    void wrongPasswordAndUnknownEmailGiveSame401() throws Exception {
        postJson("/api/v1/auth/register", registerJson("wrong@example.com", PASSWORD)).andExpect(status().isCreated());

        postJson("/api/v1/auth/login", loginJson("wrong@example.com", "Password999!"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        postJson("/api/v1/auth/login", loginJson("nobody@example.com", PASSWORD))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void inactiveAccountIs403OnLogin() throws Exception {
        postJson("/api/v1/auth/register", registerJson("gone@example.com", PASSWORD)).andExpect(status().isCreated());
        User user = userRepository.findByEmailIgnoreCase("gone@example.com").orElseThrow();
        user.setActive(false);
        userRepository.flush();

        postJson("/api/v1/auth/login", loginJson("gone@example.com", PASSWORD))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_INACTIVE"));
    }

    @Test
    void deactivatedAfterLoginIs403OnMe() throws Exception {
        postJson("/api/v1/auth/register", registerJson("later@example.com", PASSWORD)).andExpect(status().isCreated());
        String token = loginToken("later@example.com");
        User user = userRepository.findByEmailIgnoreCase("later@example.com").orElseThrow();
        user.setActive(false);
        userRepository.flush();

        mvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_INACTIVE"));
    }

    @Test
    void meWithoutTokenIs401() throws Exception {
        mvc.perform(get("/api/v1/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(header().exists(TraceIdFilter.HEADER))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void meWithGarbageTokenIs401() throws Exception {
        mvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer not.a.token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void meForUserThatNoLongerExistsIs404() throws Exception {
        String token = jwtService.issue(new AuthenticatedUser(987654L, "ghost@example.com", Set.of(RoleName.LEARNER)));

        mvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void healthIsPublic() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }
}
