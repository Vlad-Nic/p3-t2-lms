package com.revature.p2.team.lms.identity.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.revature.p2.team.lms.common.security.RoleName;
import com.revature.p2.team.lms.identity.dto.UserSummary;
import com.revature.p2.team.lms.identity.model.Role;
import com.revature.p2.team.lms.identity.model.User;
import com.revature.p2.team.lms.identity.model.UserRole;
import com.revature.p2.team.lms.identity.repository.RoleRepository;
import com.revature.p2.team.lms.identity.repository.UserRepository;
import com.revature.p2.team.lms.identity.repository.UserRoleRepository;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/**
 * Runs against the real V2 tables in H2 (MySQL mode), so it also proves the
 * entity mappings match the migration. Each test rolls back.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class IdentityServiceImplTest {

    @Autowired private IdentityService identityService;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRoleRepository userRoleRepository;

    private User trainer;
    private User inactiveLearner;
    private User formerAdmin;

    private User createUser(String email, RoleName role) {
        User user = userRepository.save(new User(email, "hash", "First", "Last"));
        Role roleEntity = roleRepository.findByName(role).orElseThrow();
        userRoleRepository.save(new UserRole(user, roleEntity));
        return user;
    }

    @BeforeEach
    void setUp() {
        trainer = createUser("trainer.test@lms.dev", RoleName.TRAINER);

        inactiveLearner = createUser("inactive.test@lms.dev", RoleName.LEARNER);
        inactiveLearner.setActive(false);

        formerAdmin = userRepository.save(new User("former.admin@lms.dev", "hash", "Fay", "Former"));
        UserRole revoked = userRoleRepository.save(
                new UserRole(formerAdmin, roleRepository.findByName(RoleName.ADMIN).orElseThrow()));
        revoked.setActive(false);

        userRepository.flush();
    }

    @Test
    void findUserById_returnsSummaryWithActiveRoles() {
        UserSummary summary = identityService.findUserById(trainer.getId()).orElseThrow();

        assertThat(summary.email()).isEqualTo("trainer.test@lms.dev");
        assertThat(summary.firstName()).isEqualTo("First");
        assertThat(summary.lastName()).isEqualTo("Last");
        assertThat(summary.roles()).containsExactly(RoleName.TRAINER);
        assertThat(summary.active()).isTrue();
    }

    @Test
    void findUserById_unknownOrNullId_isEmpty() {
        assertThat(identityService.findUserById(999_999L)).isEmpty();
        assertThat(identityService.findUserById(null)).isEmpty();
    }

    @Test
    void isActiveUserWithRole_rules() {
        assertThat(identityService.isActiveUserWithRole(trainer.getId(), RoleName.TRAINER)).isTrue();
        assertThat(identityService.isActiveUserWithRole(trainer.getId(), RoleName.ADMIN)).isFalse();
        assertThat(identityService.isActiveUserWithRole(inactiveLearner.getId(), RoleName.LEARNER)).isFalse();
        assertThat(identityService.isActiveUserWithRole(formerAdmin.getId(), RoleName.ADMIN)).isFalse();
        assertThat(identityService.isActiveUserWithRole(999_999L, RoleName.LEARNER)).isFalse();
    }

    @Test
    void revokedRoleLinksAreNotReturned() {
        UserSummary summary = identityService.findUserById(formerAdmin.getId()).orElseThrow();
        assertThat(summary.roles()).isEmpty();
        assertThat(summary.hasRole(RoleName.ADMIN)).isFalse();
    }

    @Test
    void repositoryLooksUpEmailsIgnoringCase() {
        assertThat(userRepository.findByEmailIgnoreCase("TRAINER.TEST@lms.dev")).isPresent();
        assertThat(userRepository.existsByEmailIgnoreCase("Trainer.Test@LMS.dev")).isTrue();
        assertThat(userRepository.existsByEmailIgnoreCase("nobody@lms.dev")).isFalse();
    }

    @Test
    void auditColumnsAreFilledOnInsertAndUpdate() {
        assertThat(trainer.getCreatedAt()).isNotNull();
        assertThat(trainer.getCreatedBy()).isEqualTo("system");

        trainer.setFirstName("Tina");
        trainer.setLastName("Turner");
        trainer.setPhone("555-0201");
        trainer.setModifiedBy("admin1@lms.dev");
        trainer.setPasswordHash("new-hash");
        User updated = userRepository.saveAndFlush(trainer);

        assertThat(updated.getModifiedAt()).isAfterOrEqualTo(updated.getCreatedAt());
        assertThat(updated.getModifiedBy()).isEqualTo("admin1@lms.dev");
        assertThat(updated.getPhone()).isEqualTo("555-0201");
        assertThat(updated.getPasswordHash()).isEqualTo("new-hash");
    }

    @Test
    void seededRolesAndLinksExposeTheirFields() {
        Role learner = roleRepository.findByName(RoleName.LEARNER).orElseThrow();
        assertThat(learner.getId()).isNotNull();
        assertThat(learner.getName()).isEqualTo(RoleName.LEARNER);
        assertThat(learner.getDescription()).isNotBlank();

        UserRole link = userRoleRepository.findAll().stream()
                .filter(ur -> ur.getUser().getId().equals(trainer.getId()))
                .findFirst().orElseThrow();
        assertThat(link.getId()).isNotNull();
        assertThat(link.getRole().getName()).isEqualTo(RoleName.TRAINER);
    }

    @Test
    void userSummaryWithNullRolesIsEmpty() {
        UserSummary summary = new UserSummary(1L, "a@lms.dev", "A", "B", null, true);
        assertThat(summary.roles()).isEmpty();
    }
}
