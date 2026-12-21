package com.syskan.lms.gateway.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.security.Principal;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

// TDD: the gateway is the only one allowed to set X-User-Id / X-User-Roles.
class UserHeadersFilterTest {

    private final UserHeadersFilter filter = new UserHeadersFilter();

    @Test
    void validTokenSetsTheUserHeadersAndReplacesFakeOnes() {
        Jwt jwt = jwt().claim("roles", List.of("LEARNER", "TRAINER")).build();

        HttpHeaders sent = run(spoofed(), new JwtAuthenticationToken(jwt, List.of(), "user-uuid"));

        assertThat(sent.get(UserHeadersFilter.USER_ID)).containsExactly("user-uuid");
        assertThat(sent.get(UserHeadersFilter.USER_ROLES)).containsExactly("LEARNER,TRAINER");
        assertThat(sent.getFirst(HttpHeaders.AUTHORIZATION)).isEqualTo("Bearer abc");
    }

    @Test
    void noLoginMeansFakeHeadersAreRemovedAndNothingIsAdded() {
        HttpHeaders sent = run(spoofed(), null);

        assertThat(sent.containsHeader(UserHeadersFilter.USER_ID)).isFalse();
        assertThat(sent.containsHeader(UserHeadersFilter.USER_ROLES)).isFalse();
    }

    @Test
    void aPrincipalThatIsNotAJwtGivesNoUserHeaders() {
        HttpHeaders sent = run(spoofed(), new TestingAuthenticationToken("someone", "pw"));

        assertThat(sent.containsHeader(UserHeadersFilter.USER_ID)).isFalse();
    }

    @Test
    void tokenWithoutRolesSetsOnlyTheUserId() {
        HttpHeaders noRoles = run(spoofed(), new JwtAuthenticationToken(jwt().build(), List.of(), "user-uuid"));
        HttpHeaders emptyRoles = run(spoofed(),
                new JwtAuthenticationToken(jwt().claim("roles", List.of()).build(), List.of(), "user-uuid"));

        assertThat(noRoles.getFirst(UserHeadersFilter.USER_ID)).isEqualTo("user-uuid");
        assertThat(noRoles.containsHeader(UserHeadersFilter.USER_ROLES)).isFalse();
        assertThat(emptyRoles.containsHeader(UserHeadersFilter.USER_ROLES)).isFalse();
    }

    @Test
    void runsBeforeEveryOtherFilter() {
        assertThat(filter.getOrder()).isEqualTo(Ordered.HIGHEST_PRECEDENCE);
    }

    private HttpHeaders run(MockServerHttpRequest request, Principal principal) {
        ServerWebExchange exchange = MockServerWebExchange.from(request);
        if (principal != null) {
            exchange = exchange.mutate().principal(Mono.just(principal)).build();
        }
        AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();
        GatewayFilterChain chain = next -> {
            forwarded.set(next);
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();

        return forwarded.get().getRequest().getHeaders();
    }

    private static MockServerHttpRequest spoofed() {
        return MockServerHttpRequest.get("/api/v1/courses")
                .header(UserHeadersFilter.USER_ID, "00000000-0000-0000-0000-000000000001")
                .header(UserHeadersFilter.USER_ROLES, "ADMIN")
                .header(HttpHeaders.AUTHORIZATION, "Bearer abc")
                .build();
    }

    private static Jwt.Builder jwt() {
        return Jwt.withTokenValue("abc").header("alg", "RS256").subject("user-uuid");
    }
}
