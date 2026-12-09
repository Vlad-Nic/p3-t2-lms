package com.revature.p2.team.lms.identity.repository;

import com.revature.p2.team.lms.common.security.RoleName;
import com.revature.p2.team.lms.identity.model.User;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Identity module only. Other modules must use IdentityService, never this repository. */
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    long countByActiveTrue();

    /** Names of the user's roles, counting only active links to active roles. */
    @Query("""
            select ur.role.name from UserRole ur
            where ur.user.id = :userId and ur.active = true and ur.role.active = true
            """)
    List<RoleName> findActiveRoleNames(@Param("userId") Long userId);

    /** Active roles for a whole page of users in one query (avoids one query per user). */
    @Query("""
            select ur.user.id as userId, ur.role.name as roleName from UserRole ur
            where ur.user.id in :userIds and ur.active = true and ur.role.active = true
            """)
    List<UserRoleView> findActiveRolesForUsers(@Param("userIds") Collection<Long> userIds);

    Page<User> findByEmailContainingIgnoreCaseOrFirstNameContainingIgnoreCaseOrLastNameContainingIgnoreCase(
            String email, String firstName, String lastName, Pageable pageable);

    /** Users whose email, first name or last name contains the text (any case). */
    default Page<User> search(String text, Pageable pageable) {
        return findByEmailContainingIgnoreCaseOrFirstNameContainingIgnoreCaseOrLastNameContainingIgnoreCase(
                text, text, text, pageable);
    }

    /** One (user id, role) pair from findActiveRolesForUsers. */
    interface UserRoleView {
        Long getUserId();

        RoleName getRoleName();
    }
}
