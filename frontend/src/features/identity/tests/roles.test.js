import { hasAnyRole, homePathFor } from "../auth/roles.js";
import { rolesFor, NAV_ITEMS } from "../../../config/navigation.js";

test("hasAnyRole", () => {
    expect(hasAnyRole(null, ["ADMIN"])).toBe(false);
    expect(hasAnyRole({}, ["ADMIN"])).toBe(false);
    expect(hasAnyRole({ roles: ["LEARNER"] }, ["ADMIN"])).toBe(false);
    expect(hasAnyRole({ roles: ["ADMIN", "TRAINER"] }, ["TRAINER"])).toBe(true);
});

test("homePathFor picks admin, then trainer, then learner", () => {
    expect(homePathFor({ roles: ["ADMIN", "TRAINER"] })).toBe("/admin");
    expect(homePathFor({ roles: ["TRAINER"] })).toBe("/trainer");
    expect(homePathFor({ roles: ["LEARNER"] })).toBe("/dashboard");
});

test("rolesFor reads the nav config and defaults to all roles", () => {
    expect(rolesFor("/admin")).toEqual(["ADMIN"]);
    expect(rolesFor("/unknown")).toEqual(["ADMIN", "TRAINER", "LEARNER"]);
    expect(NAV_ITEMS.length).toBeGreaterThan(0);
});
