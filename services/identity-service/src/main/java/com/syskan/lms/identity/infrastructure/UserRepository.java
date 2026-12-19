package com.syskan.lms.identity.infrastructure;

import com.syskan.lms.identity.domain.User;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, UUID> {

    // Login: loads the roles in the same query, because the token needs them
    // and open-in-view is off. The email must already be normalised (User.normaliseEmail).
    @EntityGraph(attributePaths = {"roles", "roles.role"})
    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    // Same, by id: for GET /users/me and the admin endpoints.
    @EntityGraph(attributePaths = {"roles", "roles.role"})
    Optional<User> findWithRolesById(UUID id);

    // Admin search (P2 behaviour): text matched anywhere in email, first or last name.
    @Query("""
            select u from User u
            where lower(u.email) like lower(concat('%', :text, '%'))
               or lower(u.firstName) like lower(concat('%', :text, '%'))
               or lower(u.lastName) like lower(concat('%', :text, '%'))
            """)
    Page<User> search(@Param("text") String text, Pageable pageable);
}
