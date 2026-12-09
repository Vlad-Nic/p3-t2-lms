package com.revature.p2.team.lms.course.controller;

import com.revature.p2.team.lms.common.logging.TraceIdFilter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Checks that the generated OpenAPI document (what Swagger UI shows)
// really describes the M2 endpoints: tags, summaries, status codes, the shared
// ApiError error body and JWT security. If someone renames an endpoint or
// removes a description, these tests fail, so the docs keep matching the code.
@SpringBootTest
@ActiveProfiles("test")
class CourseOpenApiDocsTest {

    private static final String API_ERROR_REF = "#/components/schemas/ApiError";

    @Autowired private WebApplicationContext context;
    @Autowired private TraceIdFilter traceIdFilter;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(traceIdFilter)
                .apply(springSecurity())
                .build();
    }

    // The docs are public (SecurityConfig permits /v3/api-docs/**), so no token is needed.
    @Test
    void courseAndCategoryTagsAreListed() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tags[*].name", hasItem("Courses (M2)")))
                .andExpect(jsonPath("$.tags[*].name", hasItem("Course categories (M2)")))
                .andExpect(jsonPath("$.paths['/api/v1/courses'].get.tags[0]").value("Courses (M2)"))
                .andExpect(jsonPath("$.paths['/api/v1/categories'].get.tags[0]").value("Course categories (M2)"));
    }

    @Test
    void catalogueSearchDocumentsItsQueryParameters() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/api/v1/courses'].get.summary").value("Search the course catalogue"))
                .andExpect(jsonPath("$.paths['/api/v1/courses'].get.parameters[*].name", hasItem("query")))
                .andExpect(jsonPath("$.paths['/api/v1/courses'].get.parameters[*].name", hasItem("categoryId")))
                .andExpect(jsonPath("$.paths['/api/v1/courses'].get.responses['200']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/courses'].get.responses['401'].content['*/*'].schema['$ref']")
                        .value(API_ERROR_REF));
    }

    @Test
    void createDocuments201AndValidationAndPermissionErrors() throws Exception {
        String create = "$.paths['/api/v1/courses'].post";
        mvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath(create + ".summary").value("Create a course (starts as DRAFT)"))
                .andExpect(jsonPath(create + ".requestBody").exists())
                .andExpect(jsonPath(create + ".responses['201']").exists())
                .andExpect(jsonPath(create + ".responses['400'].description", containsString("VALIDATION_FAILED")))
                .andExpect(jsonPath(create + ".responses['400'].content['*/*'].schema['$ref']").value(API_ERROR_REF))
                .andExpect(jsonPath(create + ".responses['403']").exists());
    }

    @Test
    void publishDocumentsTheNotReadyConflict() throws Exception {
        String publish = "$.paths['/api/v1/courses/{courseId}/publish'].patch";
        mvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath(publish + ".summary").value("Publish a course"))
                .andExpect(jsonPath(publish + ".responses['200']").exists())
                .andExpect(jsonPath(publish + ".responses['404']").exists())
                .andExpect(jsonPath(publish + ".responses['409'].description", containsString("COURSE_NOT_READY")));
    }

    @Test
    void deleteEndpointsDocument204AndConflicts() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/api/v1/courses/{courseId}'].delete.responses['204']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/courses/{courseId}'].delete.responses['409'].description",
                        containsString("COURSE_PUBLISHED")))
                .andExpect(jsonPath("$.paths['/api/v1/categories/{categoryId}'].delete.responses['409'].description",
                        containsString("CATEGORY_IN_USE")));
    }

    @Test
    void errorBodySchemaAndBearerSecurityAreDocumented() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.components.schemas.ApiError.properties.code").exists())
                .andExpect(jsonPath("$.components.schemas.ApiError.properties.traceId").exists())
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
                .andExpect(jsonPath("$.security[0].bearerAuth").exists());
    }
}
