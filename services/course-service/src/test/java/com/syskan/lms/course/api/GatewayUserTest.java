package com.syskan.lms.course.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.syskan.lms.course.application.CourseAccessException;
import com.syskan.lms.course.application.CourseActor;
import com.syskan.lms.course.config.JwtRolesConverter;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

class GatewayUserTest {
    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void usesValidatedJwtIdentityAndAuthoritiesInsteadOfRequestHeaders() {
        UUID trainerId = UUID.randomUUID();
        Jwt jwt = Jwt.withTokenValue("test-token")
                .header("alg", "RS256")
                .subject(trainerId.toString())
                .claim("roles", List.of("TRAINER"))
                .build();
        SecurityContextHolder.getContext().setAuthentication(
                new JwtAuthenticationToken(jwt, new JwtRolesConverter().convert(jwt), trainerId.toString()));

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-User-Id", UUID.randomUUID().toString());
        request.addHeader("X-User-Roles", "ADMIN");

        GatewayUser user = new GatewayUser(request, false);

        assertThat(user.writer()).isEqualTo(new CourseActor(trainerId, false));
        assertThat(user.reader()).isEqualTo(new CourseActor(trainerId, false));
    }

    @Test
    void learnerJwtCanReadButCannotWrite() {
        UUID learnerId = UUID.randomUUID();
        Jwt jwt = Jwt.withTokenValue("test-token")
                .header("alg", "RS256")
                .subject(learnerId.toString())
                .claim("roles", List.of("LEARNER"))
                .build();
        SecurityContextHolder.getContext().setAuthentication(
                new JwtAuthenticationToken(jwt, new JwtRolesConverter().convert(jwt), learnerId.toString()));

        GatewayUser user = new GatewayUser(new MockHttpServletRequest(), false);

        user.requireReader();
        assertThat(user.reader()).isNull();
        assertThatThrownBy(user::writer).isInstanceOf(CourseAccessException.class)
                .hasMessageContaining("Trainer or admin required");
    }

    @Test
    void adminJwtReaderReturnsAdminActor() {
        UUID adminId = UUID.randomUUID();
        Jwt jwt = Jwt.withTokenValue("test-token")
                .header("alg", "RS256")
                .subject(adminId.toString())
                .claim("roles", List.of("ADMIN"))
                .build();
        SecurityContextHolder.getContext().setAuthentication(
                new JwtAuthenticationToken(jwt, new JwtRolesConverter().convert(jwt), adminId.toString()));

        GatewayUser user = new GatewayUser(new MockHttpServletRequest(), false);

        assertThat(user.reader()).isEqualTo(new CourseActor(adminId, true));
    }
}