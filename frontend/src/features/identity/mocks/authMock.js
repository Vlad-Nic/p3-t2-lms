import { AuthApiError } from "../services/authErrors.js";

// Same users as backend data-dev.sql. Password for all: Password123!
export const MOCK_PASSWORD = "Password123!";
const seedUsers = [
    { id: 1, email: "admin1@lms.dev", firstName: "Alice", lastName: "Admin", roles: ["ADMIN", "TRAINER"], active: true, password: MOCK_PASSWORD },
    { id: 3, email: "trainer1@lms.dev", firstName: "Tina", lastName: "Turner", roles: ["TRAINER"], active: true, password: MOCK_PASSWORD },
    { id: 7, email: "learner1@lms.dev", firstName: "Liam", lastName: "Lopez", roles: ["LEARNER"], active: true, password: MOCK_PASSWORD },
    { id: 15, email: "inactive@lms.dev", firstName: "Ivan", lastName: "Inactive", roles: ["LEARNER"], active: false, password: MOCK_PASSWORD },
];

// Builds a mock with the same methods as httpAuthApi, so pages can't tell the difference.
// Registered users live in memory and disappear on page reload.
export function createMockAuthApi() {
    const users = seedUsers.map((u) => ({ ...u }));
    let nextId = 100;

    function toPublic({ password, active, ...user }) {
        return user;
    }

    return {
        async login({ email, password }) {
            const user = users.find((u) => u.email === email);
            if (!user || password !== user.password) {
                throw new AuthApiError(401, "INVALID_CREDENTIALS", "Invalid email or password");
            }
            if (!user.active) {
                throw new AuthApiError(403, "ACCOUNT_INACTIVE", "Account is inactive");
            }
            return { accessToken: `mock-token-${user.id}`, tokenType: "Bearer", expiresIn: 3600, user: toPublic(user) };
        },

        async register({ firstName, lastName, email, password }) {
            if (users.some((u) => u.email === email)) {
                throw new AuthApiError(409, "EMAIL_ALREADY_REGISTERED", "Email already registered");
            }
            const user = { id: nextId++, email, firstName, lastName, roles: ["LEARNER"], active: true, password };
            users.push(user);
            return toPublic(user);
        },
    };
}

export const mockAuthApi = createMockAuthApi();
