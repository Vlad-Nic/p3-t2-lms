package com.syskan.lms.identity.domain;

// The three LMS roles, same as P2 and the rows seeded by V1.
// These exact names go into the JWT "roles" claim (PR 2), e.g. ["ADMIN"].
public enum RoleName {
    ADMIN,
    TRAINER,
    LEARNER
}
