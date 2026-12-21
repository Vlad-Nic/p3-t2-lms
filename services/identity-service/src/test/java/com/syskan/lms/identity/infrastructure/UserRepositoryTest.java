package com.syskan.lms.identity.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.syskan.lms.identity.domain.Role;
import com.syskan.lms.identity.domain.RoleName;
import com.syskan.lms.identity.domain.User;
import com.syskan.lms.identity.domain.UserStatus;
import com.syskan.lms.identity.support.MySqlTestBase;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.transaction.annotation.Transactional;

// TDD: written before the entities and repositories. Real MySQL; every test is rolled back.
@SpringBootTest
@Transactional
class UserRepositoryTest extends MySqlTestBase {

    @Autowired
    private UserRepository users;

    @Autowired
    private RoleRepository roles;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void seededRolesAreFoundByName() {
        assertThat(roles.findByName(RoleName.ADMIN)).map(Role::getName).contains(RoleName.ADMIN);
        assertThat(roles.findByNameIn(List.of(RoleName.TRAINER, RoleName.LEARNER)))
                .extracting(Role::getName).containsExactlyInAnyOrder(RoleName.TRAINER, RoleName.LEARNER);
    }

    @Test
    void savedUserIsFoundByEmailWithRolesAndCommonColumns() {
        User saved = users.saveAndFlush(newLearner("Ana@Example.com"));
        clearCache();

        User found = users.findByEmail("ana@example.com").orElseThrow();

        assertThat(found.getId()).isEqualTo(saved.getId());
        assertThat(found.getEmail()).isEqualTo("ana@example.com");
        assertThat(found.roleNames()).containsExactly(RoleName.LEARNER);
        assertThat(found.getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(found.getCreatedAt()).isNotNull();
        assertThat(found.getUpdatedAt()).isEqualTo(found.getCreatedAt());
        assertThat(found.getCreatedBy()).isEqualTo("system");
        assertThat(found.getVersion()).isZero();
        assertThat(users.existsByEmail("ana@example.com")).isTrue();
        assertThat(users.existsByEmail("nobody@example.com")).isFalse();
        assertThat(users.findByEmail("nobody@example.com")).isEmpty();
    }

    @Test
    void findWithRolesByIdLoadsTheRoles() {
        UUID id = users.saveAndFlush(newLearner("ana@example.com")).getId();
        clearCache();

        assertThat(users.findWithRolesById(id)).map(User::roleNames).contains(java.util.Set.of(RoleName.LEARNER));
        assertThat(users.findWithRolesById(UUID.randomUUID())).isEmpty();
    }

    @Test
    void sameEmailCannotRegisterTwice() {
        users.saveAndFlush(newLearner("ana@example.com"));

        assertThatThrownBy(() -> users.saveAndFlush(newLearner("ANA@example.com")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void replacedRolesAreSavedAndOldLinksDeleted() {
        User user = users.saveAndFlush(newLearner("ana@example.com"));
        UUID admin = UUID.randomUUID();

        user.replaceRoles(roles.findByNameIn(List.of(RoleName.TRAINER, RoleName.ADMIN)), admin);
        users.saveAndFlush(user);
        clearCache();

        User found = users.findWithRolesById(user.getId()).orElseThrow();
        assertThat(found.roleNames()).containsExactlyInAnyOrder(RoleName.TRAINER, RoleName.ADMIN);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM user_roles WHERE user_id = ?",
                Integer.class, user.getId().toString())).isEqualTo(2);
        // The new links record who added them.
        assertThat(jdbc.queryForList("SELECT DISTINCT created_by FROM user_roles WHERE user_id = ?",
                String.class, user.getId().toString())).containsExactly(admin.toString());
    }

    @Test
    void lockoutAndStatusArePersisted() {
        User user = users.saveAndFlush(newLearner("ana@example.com"));
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        for (int i = 0; i < User.MAX_FAILED_LOGINS; i++) {
            user.recordFailedLogin(now);
        }
        user.changeStatus(UserStatus.INACTIVE, UUID.randomUUID());
        users.saveAndFlush(user);
        clearCache();

        User found = users.findById(user.getId()).orElseThrow();
        assertThat(found.getLockedUntil()).isEqualTo(now.plus(User.LOCK_DURATION));
        assertThat(found.isLocked(now)).isTrue();
        assertThat(found.getStatus()).isEqualTo(UserStatus.INACTIVE);
        assertThat(found.getVersion()).isEqualTo(1L);
        assertThat(found.getUpdatedAt()).isAfterOrEqualTo(found.getCreatedAt());
    }

    @Test
    void staleCopyCannotOverwriteANewerChange() {
        User user = users.saveAndFlush(newLearner("ana@example.com"));
        // Someone else saves the same user first: the row's version moves from 0 to 1.
        jdbc.update("UPDATE users SET first_name = 'Theirs', version = version + 1 WHERE id = ?",
                user.getId().toString());

        user.updateProfile("Mine", "Lima", null);

        assertThatThrownBy(() -> users.saveAndFlush(user))
                .isInstanceOf(ObjectOptimisticLockingFailureException.class);
    }

    @Test
    void adminSearchMatchesEmailOrNamesAndPages() {
        users.save(newLearner("ana@example.com", "Ana", "Lima"));
        users.save(newLearner("bruno@example.com", "Bruno", "Costa"));
        users.save(newLearner("carla@school.org", "Carla", "Anand"));
        users.flush();

        assertThat(users.search("ana", PageRequest.of(0, 10, Sort.by("email"))).getContent())
                .extracting(User::getEmail).containsExactly("ana@example.com", "carla@school.org");
        assertThat(users.search("EXAMPLE", PageRequest.of(0, 10)).getTotalElements()).isEqualTo(2);
        assertThat(users.search("costa", PageRequest.of(0, 10)).getContent())
                .extracting(User::getEmail).containsExactly("bruno@example.com");

        Page<User> firstPage = users.search("", PageRequest.of(0, 2));
        assertThat(firstPage.getContent()).hasSize(2);
        assertThat(firstPage.getTotalElements()).isEqualTo(3);
    }

    // ----- helpers -----

    private User newLearner(String email) {
        return newLearner(email, "Ana", "Lima");
    }

    private User newLearner(String email, String first, String last) {
        return User.registerLearner(email, "hash", first, last, roles.findByName(RoleName.LEARNER).orElseThrow());
    }

    // Sends pending SQL and forgets cached objects, so the next read really comes from MySQL.
    private void clearCache() {
        entityManager.flush();
        entityManager.clear();
    }
}
