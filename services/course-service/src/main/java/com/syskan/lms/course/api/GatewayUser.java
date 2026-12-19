package com.syskan.lms.course.api;

import com.syskan.lms.course.application.CourseAccessException;
import com.syskan.lms.course.application.CourseActor;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.context.annotation.RequestScope;
import org.springframework.stereotype.Component;

// Enable ONLY behind an isolated gateway that validates tokens and replaces both identity headers.
@Component
@RequestScope
public class GatewayUser {
    private final String user;
    private final List<String> roles;

    public GatewayUser(HttpServletRequest request, @Value("${course.trust-gateway:false}") boolean trusted) {
        user = trusted ? request.getHeader("X-User-Id") : null;
        String values = request.getHeader("X-User-Roles");
        roles = values == null ? List.of() : Arrays.stream(values.split(",")).map(String::strip).toList();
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

    public CourseActor writer() {
        UUID id = identity();
        boolean admin = roles.contains("ADMIN");
        if (!admin && !roles.contains("TRAINER")) {
            throw new CourseAccessException("FORBIDDEN", "Trainer or admin required");
        }
        return new CourseActor(id, admin);
    }
}
