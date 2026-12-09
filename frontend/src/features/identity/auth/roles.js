// Role names match the backend roles table (ADMIN, TRAINER, LEARNER).
export const ROLES = Object.freeze({ ADMIN: "ADMIN", TRAINER: "TRAINER", LEARNER: "LEARNER" });
export const ALL_ROLES = Object.freeze([ROLES.ADMIN, ROLES.TRAINER, ROLES.LEARNER]);

export function hasAnyRole(user, allowedRoles) {
    if (!user) return false;
    return (user.roles ?? []).some((role) => allowedRoles.includes(role));
}

// Where each user lands after logging in. Admin wins over trainer, trainer over learner.
export function homePathFor(user) {
    if (hasAnyRole(user, [ROLES.ADMIN])) return "/admin";
    if (hasAnyRole(user, [ROLES.TRAINER])) return "/trainer";
    return "/dashboard";
}
