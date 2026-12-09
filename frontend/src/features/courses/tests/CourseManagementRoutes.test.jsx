// Step 20: the route wrappers read the signed-in user and the URL.
// The real AuthProvider is used with a saved session; HTTP calls are mocked.
import { render, screen } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { AuthProvider } from "../../identity/auth/AuthContext.jsx";
import { saveSession, clearSession } from "../../identity/services/session.js";
import * as courseApi from "../services/courseApi.js";
import {
    CatalogueWithManageLink,
    EditCourseRoute,
    ManageCategoriesRoute,
    ManageCoursesRoute,
    NewCourseRoute,
} from "../pages/CourseManagementRoutes.jsx";

const empty = (size) => ({ items: [], page: 0, size, totalElements: 0, totalPages: 0 });
const fakeClient = { setUnauthorizedHandler: () => () => {} };

beforeEach(() => {
    jest.spyOn(courseApi, "listManageableCourses").mockResolvedValue(empty(20));
    jest.spyOn(courseApi, "listCategories").mockResolvedValue(empty(100));
    jest.spyOn(courseApi, "searchCourses").mockResolvedValue([]);
    jest.spyOn(courseApi, "searchCoursesPage").mockResolvedValue(empty(100));
    jest.spyOn(courseApi, "getCourse").mockResolvedValue({
        id: 5, title: "SQL Basics", description: "d", status: "DRAFT", objectives: [], prerequisites: [],
    });
});
afterEach(() => {
    clearSession();
    jest.restoreAllMocks();
});

function renderAs(roles, path) {
    saveSession({ accessToken: "t", user: { id: 1, firstName: "Ann", roles } });
    return render(
        <AuthProvider apiClient={fakeClient}>
            <MemoryRouter initialEntries={[path]}>
                <Routes>
                    <Route path="/courses" element={<CatalogueWithManageLink />} />
                    <Route path="/courses/manage" element={<ManageCoursesRoute />} />
                    <Route path="/courses/new" element={<NewCourseRoute />} />
                    <Route path="/courses/:courseId/edit" element={<EditCourseRoute />} />
                    <Route path="/courses/categories" element={<ManageCategoriesRoute />} />
                </Routes>
            </MemoryRouter>
        </AuthProvider>,
    );
}

test("the catalogue shows 'Manage my courses' only to trainers and admins", async () => {
    const { unmount } = renderAs(["LEARNER"], "/courses");
    expect(await screen.findByRole("heading", { level: 1, name: "Course catalogue" })).toBeInTheDocument();
    expect(screen.queryByRole("link", { name: "Manage my courses" })).not.toBeInTheDocument();
    unmount();

    renderAs(["TRAINER"], "/courses");
    expect(await screen.findByRole("link", { name: "Manage my courses" })).toHaveAttribute("href", "/courses/manage");
});

test("an admin gets the categories link on the manage page", async () => {
    renderAs(["ADMIN"], "/courses/manage");
    expect(await screen.findByRole("link", { name: "Manage categories" })).toBeInTheDocument();
});

test("new, edit and categories routes open their pages", async () => {
    const first = renderAs(["TRAINER"], "/courses/new");
    expect(screen.getByRole("heading", { name: "New course" })).toBeInTheDocument();
    first.unmount();

    const second = renderAs(["ADMIN"], "/courses/5/edit");
    expect(await screen.findByRole("heading", { name: "Edit: SQL Basics" })).toBeInTheDocument();
    expect(courseApi.getCourse).toHaveBeenCalledWith("5");
    expect(screen.getByLabelText("Trainer user ID")).toBeInTheDocument();
    second.unmount();

    renderAs(["ADMIN"], "/courses/categories");
    expect(await screen.findByText("No categories yet.")).toBeInTheDocument();
});
