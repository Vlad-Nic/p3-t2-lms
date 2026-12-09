package com.revature.p2.team.lms.notification.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.revature.p2.team.lms.notification.model.Notification;
import com.revature.p2.team.lms.notification.repository.NotificationRepository;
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
class NotificationControllerTest {

    private static final String NOTIFICATIONS = "/api/v1/notifications";
    private static final String MARK_READ = NOTIFICATIONS + "/{id}/read";
    private static final String OWNER_EMAIL = "m6-notification-owner@example.test";
    private static final String OTHER_EMAIL = "m6-notification-other@example.test";
    private static final String PASSWORD = "Sprint2TestPass9!";

    @Autowired
    private WebApplicationContext context;

    @Autowired
    @Qualifier("springSecurityFilterChain")
    private Filter securityFilter;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private NotificationRepository repository;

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
    void requiresAuthenticationForBothOperations() throws Exception {
        mvc.perform(get(NOTIFICATIONS)).andExpect(status().isUnauthorized());
        mvc.perform(patch(MARK_READ, 1)).andExpect(status().isUnauthorized());
    }

    @Test
    void listsAndMarksOnlyTheSignedInUsersNotifications() throws Exception {
        String bearer = "Bearer " + registerAndLogin();
        Long ownerId = userId(OWNER_EMAIL);

        jdbcTemplate.update(
                "INSERT INTO users (email, password_hash, first_name, last_name) VALUES (?, ?, ?, ?)",
                OTHER_EMAIL, "test-password-hash", "Other", "Learner");

        Notification own = repository.saveAndFlush(new Notification(ownerId, "Enrollment confirmed"));
        Notification other = repository.saveAndFlush(
                new Notification(userId(OTHER_EMAIL), "Assessment result available"));

        mvc.perform(get(NOTIFICATIONS).header(AUTHORIZATION, bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(own.getId().intValue()))
                .andExpect(jsonPath("$[0].title").value("Enrollment confirmed"))
                .andExpect(jsonPath("$[0].read").value(false));

        mvc.perform(patch(MARK_READ, other.getId()).header(AUTHORIZATION, bearer))
                .andExpect(status().isNotFound());

        mvc.perform(patch(MARK_READ, own.getId()).header(AUTHORIZATION, bearer))
                .andExpect(status().isNoContent());
        mvc.perform(patch(MARK_READ, own.getId()).header(AUTHORIZATION, bearer))
                .andExpect(status().isNoContent());

        entityManager.flush();
        entityManager.clear();

        mvc.perform(get(NOTIFICATIONS).header(AUTHORIZATION, bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].read").value(true));

        assertThat(jdbcTemplate.queryForObject(
                "SELECT is_read FROM notifications WHERE id = ?", Boolean.class, other.getId()))
                .isFalse();
    }

    private Long userId(String email) {
        return jdbcTemplate.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, email);
    }

    private String registerAndLogin() throws Exception {
        mvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s","firstName":"Test","lastName":"Learner"}
                                """.formatted(OWNER_EMAIL, PASSWORD)))
                .andExpect(status().is2xxSuccessful());

        String response = mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s"}
                                """.formatted(OWNER_EMAIL, PASSWORD)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        return JsonPath.read(response, "$.accessToken");
    }
}
