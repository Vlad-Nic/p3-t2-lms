package com.revature.p2.team.lms.common.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

/** Plain unit test: no Spring context, just the SecurityContextHolder. */
class CurrentUserTest {

    private final CurrentUser currentUser = new CurrentUser();

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    private void logIn(AuthenticatedUser user) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                user, null, List.of(new SimpleGrantedAuthority("ROLE_TRAINER"))));
    }

    @Test
    void readsTheLoggedInUser() {
        logIn(new AuthenticatedUser(3L, "trainer1@lms.dev", Set.of(RoleName.TRAINER)));

        assertThat(currentUser.require().email()).isEqualTo("trainer1@lms.dev");
        assertThat(currentUser.id()).isEqualTo(3L);
        assertThat(currentUser.hasRole(RoleName.TRAINER)).isTrue();
        assertThat(currentUser.hasRole(RoleName.ADMIN)).isFalse();
    }

    @Test
    void nobodyLoggedIn_findIsEmptyAndRequireThrows() {
        assertThat(currentUser.find()).isEmpty();
        assertThat(currentUser.hasRole(RoleName.LEARNER)).isFalse();
        assertThatThrownBy(currentUser::require)
                .isInstanceOf(AuthenticationCredentialsNotFoundException.class);
        assertThatThrownBy(currentUser::id)
                .isInstanceOf(AuthenticationCredentialsNotFoundException.class);
    }

    @Test
    void anonymousOrUnauthenticatedTokensDoNotCount() {
        SecurityContextHolder.getContext().setAuthentication(new AnonymousAuthenticationToken(
                "key", "anonymousUser", List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS"))));
        assertThat(currentUser.find()).isEmpty();

        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                new AuthenticatedUser(1L, "a@lms.dev", Set.of(RoleName.ADMIN)), null));
        assertThat(currentUser.find()).isEmpty();
    }

    @Test
    void authenticatedUserHelpers() {
        AuthenticatedUser admin = new AuthenticatedUser(1L, "admin1@lms.dev", Set.of(RoleName.ADMIN, RoleName.TRAINER));
        AuthenticatedUser noRoles = new AuthenticatedUser(2L, "x@lms.dev", null);

        assertThat(admin.isAdmin()).isTrue();
        assertThat(admin.hasRole(RoleName.TRAINER)).isTrue();
        assertThat(noRoles.roles()).isEmpty();
        assertThat(noRoles.isAdmin()).isFalse();
    }
}
