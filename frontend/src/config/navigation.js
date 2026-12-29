import { ALL_ROLES, ROLES } from "../features/identity/auth/roles.js";

// One list for the nav bar AND the route guards, so they can never disagree.
// Each module adds its own entry here; set roles to who may open the page.
export const NAV_ITEMS = Object.freeze([
    { to: "/dashboard", label: "Dashboard", roles: ALL_ROLES },
    { to: "/courses", label: "Course catalogue", roles: ALL_ROLES },
    { to: "/assistant", label: "Assistant", roles: ALL_ROLES },
    { to: "/my-learning", label: "My learning", roles: [ROLES.LEARNER] },
    { to: "/trainer", label: "Trainer workspace", roles: [ROLES.TRAINER, ROLES.ADMIN] },
    { to: "/trainer/assessments", label: "Manage assessments", roles: [ROLES.TRAINER] },
    { to: "/admin", label: "Admin", roles: [ROLES.ADMIN] },
    { to: "/admin/users", label: "Manage users", roles: [ROLES.ADMIN] },
    { to: "/admin/reviews", label: "Review moderation", roles: [ROLES.ADMIN] },
    { to: "/notifications/preferences", label: "Notification settings", roles: ALL_ROLES },
]);

export function rolesFor(path) {
    return NAV_ITEMS.find((item) => item.to === path)?.roles ?? ALL_ROLES;
}
