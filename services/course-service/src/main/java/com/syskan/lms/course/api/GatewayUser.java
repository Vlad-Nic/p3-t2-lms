package com.syskan.lms.course.api;

import com.syskan.lms.course.application.CourseAccessException;
import com.syskan.lms.course.application.CourseActor;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.context.annotation.RequestScope;
import org.springframework.stereotype.Component;

// Prefer the service-validated JWT; the optional header fallback is only for trusted test setups.
@Component
@RequestScope
public class GatewayUser {
    private final String user;
    private final List<String> roles;

    public GatewayUser(HttpServletRequest request, @Value("${course.trust-gateway:false}") boolean trusted) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken jwtAuthentication) {
            // The validated JWT is authoritative. Gateway headers cannot replace its identity or roles.
            user = jwtAuthentication.getToken().getSubject();
            roles = jwtAuthentication.getAuthorities().stream()
                    .map(GrantedAuthority::getAuthority)
                    .filter(authority -> authority.startsWith("ROLE_"))
                    .map(authority -> authority.substring("ROLE_".length()))
                    .toList();
        } else {
            // Preserve the isolated gateway-header path for existing tests; production defaults to false.
            user = trusted ? request.getHeader("X-User-Id") : null;
            String values = request.getHeader("X-User-Roles");
            roles = values == null ? List.of()
                    : Arrays.stream(values.split(",")).map(String::strip).toList();
        }
    }

    private UUID identity() {
        if (user == null || !user.matches("(?i)[a-f0-9]{8}(-[a-f0-9]{4}){3}-[a-f0-9]{12}")) {
            throw new CourseAccessException("UNAUTHENTICATED", "Gateway authentication required");
        }
        return UUID.fromString(user);
    }

    public void requireReader() {
        if (roles.contains("LEARNER")) {
            identity();
        } else {
            writer();
        }
    }

    // Returns a CourseActor for trainers/admins who may view their own or any drafts,
    // or null for a learner-only caller who may only view published courses.
    public CourseActor reader() {
        if (roles.contains("ADMIN") || roles.contains("TRAINER")) {
            return writer();
        }
        requireReader();
        return null;
    }

    public CourseActor writer() {
        UUID id = identity();
        boolean admin = roles.contains("ADMIN");
        if (!admin && !roles.contains("TRAINER")) {
            throw new CourseAccessException("FORBIDDEN", "Trainer or admin required");
        }
        return new CourseActor(id, admin);
    }
}
