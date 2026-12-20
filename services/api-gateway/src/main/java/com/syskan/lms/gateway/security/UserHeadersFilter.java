package com.syskan.lms.gateway.security;

import java.util.List;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

// Runs on every routed request:
//   1. ALWAYS removes X-User-Id / X-User-Roles sent by the client, so nobody can fake them.
//   2. If the token was valid, sets them from the token: X-User-Id = sub, X-User-Roles = "A,B".
// The original Authorization header is passed through unchanged, so services can (and should)
// still check the JWT themselves (design §3.4).
@Component
public class UserHeadersFilter implements GlobalFilter, Ordered {

    public static final String USER_ID = "X-User-Id";
    public static final String USER_ROLES = "X-User-Roles";

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        return exchange.getPrincipal()
                .filter(JwtAuthenticationToken.class::isInstance)
                .map(principal -> withUser(exchange, ((JwtAuthenticationToken) principal).getToken()))
                .defaultIfEmpty(withUser(exchange, null))
                .flatMap(chain::filter);
    }

    static ServerWebExchange withUser(ServerWebExchange exchange, Jwt jwt) {
        ServerHttpRequest request = exchange.getRequest().mutate().headers(headers -> {
            headers.remove(USER_ID);
            headers.remove(USER_ROLES);
            if (jwt != null) {
                headers.set(USER_ID, jwt.getSubject());
                List<String> roles = jwt.getClaimAsStringList("roles");
                if (roles != null && !roles.isEmpty()) {
                    headers.set(USER_ROLES, String.join(",", roles));
                }
            }
        }).build();
        return exchange.mutate().request(request).build();
    }

    // First, before any routing filter sends the request on.
    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
