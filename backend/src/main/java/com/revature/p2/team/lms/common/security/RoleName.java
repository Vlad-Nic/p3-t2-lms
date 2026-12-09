package com.revature.p2.team.lms.common.security;

/**
 * The three LMS roles, matching the rows in the roles table (V2).
 * Spring Security sees them as authorities ROLE_ADMIN, ROLE_TRAINER, ROLE_LEARNER,
 * so controllers can use @PreAuthorize("hasRole('TRAINER')").
 */
public enum RoleName {
    ADMIN,
    TRAINER,
    LEARNER
}
