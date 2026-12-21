package com.syskan.lms.identity.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

// 401/403 from the security filters use the same ApiError body as every other error.
class SecurityErrorHandlerTest {

    private final JsonMapper json = JsonMapper.builder().build();
    private final SecurityErrorHandler handler = new SecurityErrorHandler(json);
    private final MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/users/me");
    private final MockHttpServletResponse response = new MockHttpServletResponse();

    @Test
    void missingOrBadTokenIs401WithApiErrorBody() throws Exception {
        handler.commence(request, response, new InsufficientAuthenticationException("no token"));

        JsonNode body = json.readTree(response.getContentAsString());
        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContentType()).startsWith("application/json");
        assertThat(response.getHeader("WWW-Authenticate")).isEqualTo("Bearer");
        assertThat(body.get("status").asInt()).isEqualTo(401);
        assertThat(body.get("code").asString()).isEqualTo("UNAUTHORIZED");
        assertThat(body.get("message").asString()).isEqualTo("Access token is missing, invalid or expired");
        assertThat(body.get("path").asString()).isEqualTo("/api/v1/users/me");
        assertThat(body.get("traceId").asString()).isNotBlank();
        assertThat(body.get("fieldErrors").isEmpty()).isTrue();
        // The internal reason is never shown.
        assertThat(response.getContentAsString()).doesNotContain("no token");
    }

    @Test
    void missingRoleIs403WithApiErrorBody() throws Exception {
        handler.handle(request, response, new AccessDeniedException("needs ADMIN"));

        JsonNode body = json.readTree(response.getContentAsString());
        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(body.get("code").asString()).isEqualTo("FORBIDDEN");
        assertThat(response.getContentAsString()).doesNotContain("needs ADMIN");
    }
}
