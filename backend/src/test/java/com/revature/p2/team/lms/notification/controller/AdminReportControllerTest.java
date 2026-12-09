package com.revature.p2.team.lms.notification.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManager;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AdminReportControllerTest {

    private static final String SUMMARY = "/api/v1/admin/reports/summary";
    private static final String PASSWORD = "Sprint2TestPass9!";

    @Autowired
    private WebApplicationContext context;

    @Autowired
    @Qualifier("springSecurityFilterChain")
    private Filter securityFilter;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private EntityManager entityManager;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(securityFilter)
                .build();
    }

    @Test
    void requiresAuthentication() throws Exception {
        mvc.perform(get(SUMMARY)).andExpect(status().isUnauthorized());
    }

    @Test
    void forbidsLearners() throws Exception {
        String bearer = registerAndLogin("m6-summary-learner@example.test", false);

        mvc.perform(get(SUMMARY).header(AUTHORIZATION, bearer))
                .andExpect(status().isForbidden());
    }

    @Test
    void returnsTheFourCountsForAnAdmin() throws Exception {
        String bearer = registerAndLogin("m6-summary-admin@example.test", true);

        mvc.perform(get(SUMMARY).header(AUTHORIZATION, bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalUsers").isNumber())
                .andExpect(jsonPath("$.totalCourses").isNumber())
                .andExpect(jsonPath("$.totalEnrolments").isNumber())
                .andExpect(jsonPath("$.totalCompletions").isNumber());
    }

    private String registerAndLogin(String email, boolean admin) throws Exception {
        mvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s","firstName":"Test","lastName":"Reporter"}
                                """.formatted(email, PASSWORD)))
                .andExpect(status().is2xxSuccessful());

        if (admin) {
            entityManager.flush();
            int inserted = jdbcTemplate.update("""
                    INSERT INTO user_roles (user_id, role_id)
                    SELECT u.id, r.id
                    FROM users u CROSS JOIN roles r
                    WHERE u.email = ? AND r.name = 'ADMIN'
                    """, email);
            assertThat(inserted).isEqualTo(1);
            entityManager.clear();
        }

        String response = mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s"}
                                """.formatted(email, PASSWORD)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        String token = JsonPath.read(response, "$.accessToken");
        return "Bearer " + token;
    }
}
