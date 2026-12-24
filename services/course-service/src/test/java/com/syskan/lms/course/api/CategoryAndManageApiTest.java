package com.syskan.lms.course.api;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.syskan.lms.course.domain.Course;
import com.syskan.lms.course.infrastructure.CategoryRepository;
import com.syskan.lms.course.infrastructure.CourseRepository;
import com.syskan.lms.course.support.MySqlTestBase;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

// /api/v1/categories and /api/v1/courses/manage with the real security filter chain and MySQL.
@SpringBootTest
class CategoryAndManageApiTest extends MySqlTestBase {
    private static final String CATEGORIES = "/api/v1/categories";
    private static final String MANAGE = "/api/v1/courses/manage";

    @Autowired WebApplicationContext context;
    @Autowired CourseRepository courses;
    @Autowired CategoryRepository categories;
    @MockitoBean JwtDecoder jwtDecoder;

    private MockMvc mvc;
    private final UUID trainerId = UUID.randomUUID();
    private final UUID otherTrainerId = UUID.randomUUID();

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        courses.deleteAll();
        categories.deleteAll();
        stubToken("trainer", trainerId, "TRAINER");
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

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private UUID createCategory(String name) throws Exception {
        mvc.perform(as("admin", json(post(CATEGORIES), "{\"name\":\"" + name + "\"}")))
                .andExpect(status().isCreated());
        return categories.findByNameIgnoreCase(name).orElseThrow().getId();
    }

    @Test
    void adminCreatesAndUpdatesAndAnyoneSignedInCanList() throws Exception {
        UUID java = createCategory("Java");
        mvc.perform(as("admin", json(post(CATEGORIES), "{\"name\":\"  Cloud \",\"description\":\"  \"}")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Cloud"))
                .andExpect(jsonPath("$.description").doesNotExist());

        // Keeping its own name (different case) is not a duplicate.
        mvc.perform(as("admin", json(put(CATEGORIES + "/" + java),
                        "{\"name\":\"JAVA\",\"description\":\" JVM courses \"}")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(java.toString()))
                .andExpect(jsonPath("$.name").value("JAVA"))
                .andExpect(jsonPath("$.description").value("JVM courses"));

        mvc.perform(as("learner", get(CATEGORIES)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].name").value("Cloud"))
                .andExpect(jsonPath("$.content[1].name").value("JAVA"));
    }

    @Test
    void duplicateNamesAreRefused() throws Exception {
        createCategory("Java");
        UUID cloud = createCategory("Cloud");

        mvc.perform(as("admin", json(post(CATEGORIES), "{\"name\":\"java\"}")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CATEGORY_EXISTS"));
        mvc.perform(as("admin", json(put(CATEGORIES + "/" + cloud), "{\"name\":\"JAVA\"}")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CATEGORY_EXISTS"));
    }

    @Test
    void invalidRequestsAndWrongRolesAreRefused() throws Exception {
        mvc.perform(get(CATEGORIES)).andExpect(status().isUnauthorized());
        mvc.perform(as("trainer", json(post(CATEGORIES), "{\"name\":\"Java\"}")))
                .andExpect(status().isForbidden());
        mvc.perform(as("learner", json(put(CATEGORIES + "/" + UUID.randomUUID()), "{\"name\":\"Java\"}")))
                .andExpect(status().isForbidden());
        mvc.perform(as("admin", json(post(CATEGORIES), "{\"name\":\" \"}")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        mvc.perform(as("admin", json(put(CATEGORIES + "/" + UUID.randomUUID()), "{\"name\":\"Java\"}")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CATEGORY_NOT_FOUND"));
        for (String query : List.of("page=-1", "size=0", "size=101", "page=2147483647&size=100")) {
            mvc.perform(as("learner", get(CATEGORIES + "?" + query))).andExpect(status().isBadRequest());
            mvc.perform(as("trainer", get(MANAGE + "?" + query))).andExpect(status().isBadRequest());
        }
    }

    @Test
    void manageListsOwnCoursesForTrainersAndAllForAdmins() throws Exception {
        save("Alpha draft", trainerId);
        save("Beta draft", trainerId);
        save("Someone else's", otherTrainerId);

        mvc.perform(as("trainer", get(MANAGE + "?page=0&size=20")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].title").value("Alpha draft"))
                .andExpect(jsonPath("$.content[0].status").value("DRAFT"))
                .andExpect(jsonPath("$.content[1].title").value("Beta draft"));
        mvc.perform(as("admin", get(MANAGE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3));
        mvc.perform(as("learner", get(MANAGE))).andExpect(status().isForbidden());
        mvc.perform(get(MANAGE)).andExpect(status().isUnauthorized());
    }

    private void save(String title, UUID owner) {
        Course course = new Course(title, "description");
        course.setTrainerId(owner);
        courses.saveAndFlush(course);
    }
}
