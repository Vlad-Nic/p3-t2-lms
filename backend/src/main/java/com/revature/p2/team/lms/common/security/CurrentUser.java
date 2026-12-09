package com.revature.p2.team.lms.common.security;

import java.util.Optional;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * The one way every module gets the logged-in user. Inject it into a service:
 *
 * <pre>
 *   Long trainerId = currentUser.id();
 *   if (!currentUser.hasRole(RoleName.ADMIN)) { ... }
 * </pre>
 *
 * The JWT filter (M1) puts an {@link AuthenticatedUser} into the security context
 * for every request with a valid token. In unit tests, simply mock this class.
 */
@Component
public class CurrentUser {

    /** The logged-in user, or empty if the request is anonymous. */
    public Optional<AuthenticatedUser> find() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            return Optional.empty();
        }
        if (auth.getPrincipal() instanceof AuthenticatedUser user) {
            return Optional.of(user);
        }
        return Optional.empty();
    }

    /** The logged-in user; throws (HTTP 401) if nobody is logged in. */
    public AuthenticatedUser require() {
        return find().orElseThrow(() ->
                new AuthenticationCredentialsNotFoundException("No authenticated user"));
    }

    /** Shortcut for require().id(). */
    public Long id() {
        return require().id();
    }

    /** True only if someone is logged in and has the role. */
    public boolean hasRole(RoleName role) {
        return find().map(user -> user.hasRole(role)).orElse(false);
    }
}
