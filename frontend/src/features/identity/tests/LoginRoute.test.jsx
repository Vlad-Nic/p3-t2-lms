import { render, screen } from "@testing-library/react";
import {
    MemoryRouter,
    Routes,
    Route,
    useLocation
} from "react-router-dom";

import LoginRoute from "../pages/LoginRoute.jsx";
import { useAuth } from "../auth/AuthContext.jsx";

jest.mock("../auth/AuthContext.jsx", () => ({
    useAuth: jest.fn()
}));

function Destination() {
    const location = useLocation();

    return <p>{location.pathname}</p>;
}

function renderLoginRoute(roles, from) {
    useAuth.mockReturnValue({
        user: { id: 1, roles },
        authApi: {},
        signIn: jest.fn()
    });

    render(
        <MemoryRouter
            initialEntries={[
                {
                    pathname: "/login",
                    state: { from }
                }
            ]}
        >
            <Routes>
                <Route
                    path="/login"
                    element={<LoginRoute />}
                />

                <Route
                    path="*"
                    element={<Destination />}
                />
            </Routes>
        </MemoryRouter>
    );
}

beforeEach(() => {
    jest.clearAllMocks();
});

describe("LoginRoute redirects", () => {
    test.each([
        [["LEARNER"], "/courses/101/edit", "/dashboard"],
        [["LEARNER"], "/courses/categories", "/dashboard"],
        [["TRAINER"], "/courses/101/edit", "/trainer"],
        [["LEARNER"], "/my-learning/101/content", "/dashboard"],
        [["ADMIN"], "/admin/users", "/admin"],
        [["LEARNER"], "/courses/101", "/dashboard"],
        [["ADMIN", "TRAINER"], "/trainer/assessments", "/admin"],
        [
            ["LEARNER"],
            "/my-learning/101/assessments",
            "/dashboard"
        ],
        [
            ["TRAINER"],
            "/my-learning/101/assessments",
            "/trainer"
        ],
        [
            ["ADMIN"],
            "/my-learning/101/assessments",
            "/admin"
        ],
        [
            ["LEARNER"],
            "/my-learning",
            "/dashboard"
        ],
        [
            ["TRAINER"],
            "/trainer/assessments",
            "/trainer"
        ],
        [
            ["LEARNER"],
            "/trainer/assessments",
            "/dashboard"
        ],
        [
            ["LEARNER"],
            undefined,
            "/dashboard"
        ],
        [
            ["TRAINER"],
            undefined,
            "/trainer"
        ],
        [
            ["ADMIN"],
            undefined,
            "/admin"
        ]
    ])(
        "redirects user with roles %j from %s to %s",
        async (roles, from, expected) => {
            renderLoginRoute(roles, from);

            expect(
                await screen.findByText(expected, {
                    exact: true
                })
            ).toBeInTheDocument();
        }
    );
});