package com.revature.p2.team.lms.common.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

class JwtAuthenticationFilterTest {

    private final JwtService jwtService =
            new JwtService(new JwtProperties("test-secret-that-is-definitely-longer-than-32-bytes", Duration.ofMinutes(5)));
    private final JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwtService);

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    private Authentication run(String authorizationHeader) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/users/me");
        if (authorizationHeader != null) {
            request.addHeader("Authorization", authorizationHeader);
        }
        MockFilterChain chain = new MockFilterChain();
        filter.doFilter(request, new MockHttpServletResponse(), chain);
        assertThat(chain.getRequest()).as("filter must always continue the chain").isNotNull();
        return SecurityContextHolder.getContext().getAuthentication();
    }

    @Test
    void validTokenAuthenticatesWithRoleAuthorities() throws Exception {
        AuthenticatedUser user = new AuthenticatedUser(3L, "trainer1@lms.dev", Set.of(RoleName.TRAINER));

        Authentication auth = run("Bearer " + jwtService.issue(user));

        assertThat(auth).isNotNull();
        assertThat(auth.isAuthenticated()).isTrue();
        assertThat(auth.getPrincipal()).isEqualTo(user);
        assertThat(auth.getAuthorities()).extracting(GrantedAuthority::getAuthority).containsExactly("ROLE_TRAINER");
    }

    @Test
    void noHeaderLeavesRequestAnonymous() throws Exception {
        assertThat(run(null)).isNull();
    }

    @Test
    void nonBearerHeaderIsIgnored() throws Exception {
        assertThat(run("Basic dXNlcjpwYXNz")).isNull();
    }

    @Test
    void invalidTokenClearsContext() throws Exception {
        assertThat(run("Bearer garbage.token.value")).isNull();
    }

    @Test
    void blankBearerTokenIsRejected() throws Exception {
        assertThat(run("Bearer    ")).isNull();
    }
}
