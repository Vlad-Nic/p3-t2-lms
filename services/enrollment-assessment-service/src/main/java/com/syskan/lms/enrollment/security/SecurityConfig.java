package com.syskan.lms.enrollment.security;

import com.syskan.lms.enrollment.common.ApiError;

import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.authentication.*;
import org.springframework.security.web.SecurityFilterChain;

import tools.jackson.databind.json.JsonMapper;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    JwtDecoder jwtDecoder(@Value("${lms.security.issuer}") String issuer,
                          @Value("${lms.security.jwk-set-uri}") String jwks) {

        // Explicit JWK URI means startup does not require identity-service to be up.
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(jwks)
                .jwsAlgorithm(SignatureAlgorithm.RS256).build();

        decoder.setJwtValidator(JwtPolicy.forIssuer(issuer));

        return decoder;
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {

        JwtGrantedAuthoritiesConverter roles = new JwtGrantedAuthoritiesConverter();
        roles.setAuthoritiesClaimName("roles");
        roles.setAuthorityPrefix("ROLE_");

        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(roles);

        return http.csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> a
                        .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                        .requestMatchers("/actuator/prometheus").hasRole("ADMIN")
                        .anyRequest().authenticated())
                .oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(converter))
                        .authenticationEntryPoint(this::unauthenticated)
                        .accessDeniedHandler(this::forbidden))
                .exceptionHandling(e -> e.authenticationEntryPoint(this::unauthenticated)
                        .accessDeniedHandler(this::forbidden))
                .build();
    }

    private void unauthenticated(HttpServletRequest req, HttpServletResponse res,
                                  org.springframework.security.core.AuthenticationException ex) throws IOException {

        res.setHeader("WWW-Authenticate", "Bearer");
        write(req, res, 401, "UNAUTHENTICATED", "Authentication is required");
    }

    private void forbidden(HttpServletRequest req, HttpServletResponse res,
                           org.springframework.security.access.AccessDeniedException ex) throws IOException {

        write(req, res, 403, "FORBIDDEN", "Access denied");
    }

    private void write(HttpServletRequest req, HttpServletResponse res, int status, String code, String message)
            throws IOException {

        res.setStatus(status);
        res.setContentType("application/json");
        
        JsonMapper.builder().build().writeValue(res.getOutputStream(),
                ApiError.of(status, code, message, req.getRequestURI(), List.of()));
    }
}
