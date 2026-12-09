// Step 20: create and edit a course (details, objectives, prerequisites, trainer).
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import CourseEditorPage from "../pages/CourseEditorPage.jsx";
import { CourseApiError } from "../services/courseApi.js";
import { managementErrorMessage } from "../services/courseErrorMessages.js";

const course = {
    id: 5, title: "SQL Basics", description: "Query data.", status: "DRAFT",
    category: { id: 3, name: "Data" }, trainer: null,
    objectives: [{ id: 50, position: 1, text: "Write SELECT" }],
    prerequisites: [{ id: 8, title: "Intro" }],
};
const page = (items) => ({ items, page: 0, size: 100, totalElements: items.length, totalPages: 1 });

function fakeApi(overrides = {}) {
    return {
        listCategories: jest.fn().mockResolvedValue(page([{ id: 3, name: "Data" }])),
        searchCoursesPage: jest.fn().mockResolvedValue(page([course, { id: 8, title: "Intro" }, { id: 9, title: "Spring" }])),
        getCourse: jest.fn().mockResolvedValue(course),
        createCourse: jest.fn().mockResolvedValue({ ...course, id: 6 }),
        updateCourse: jest.fn().mockResolvedValue({ ...course, title: "SQL Deep Dive" }),
        addObjective: jest.fn().mockResolvedValue({ ...course, objectives: [...course.objectives, { id: 51, position: 2, text: "Join tables" }] }),
        removeObjective: jest.fn().mockResolvedValue(undefined),
        addPrerequisite: jest.fn().mockResolvedValue({ ...course, prerequisites: [...course.prerequisites, { id: 9, title: "Spring" }] }),
        removePrerequisite: jest.fn().mockResolvedValue(undefined),
        assignTrainer: jest.fn().mockResolvedValue({ ...course, trainer: { id: 7, displayName: "Tina" } }),
        ...overrides,
    };
}

function renderEditor(props, path = "/courses/5/edit") {
    return render(
        <MemoryRouter initialEntries={[path]}>
            <Routes>
                <Route path="/courses/new" element={<CourseEditorPage {...props} />} />
                <Route path="/courses/5/edit" element={<CourseEditorPage courseId="5" {...props} />} />
                <Route path="/courses/6/edit" element={<p>Editing new course 6</p>} />
            </Routes>
        </MemoryRouter>,
    );
}

test("creating a course sends the details and opens its edit page", async () => {
    const api = fakeApi();
    renderEditor({ api }, "/courses/new");
    expect(screen.getByRole("heading", { name: "New course" })).toBeInTheDocument();
    expect(await screen.findByRole("option", { name: "Data" })).toBeInTheDocument();

    await userEvent.type(screen.getByLabelText("Title"), "SQL Basics");
    await userEvent.type(screen.getByLabelText("Description"), "Query data.");
    await userEvent.click(screen.getByRole("button", { name: "Create course" }));

    expect(api.createCourse).toHaveBeenCalledWith({ title: "SQL Basics", description: "Query data.", categoryId: null });
    expect(await screen.findByText("Editing new course 6")).toBeInTheDocument();
    expect(api.searchCoursesPage).not.toHaveBeenCalled();
});

test("a failed create stays on the form with a plain message", async () => {
    const api = fakeApi({
        createCourse: jest.fn().mockRejectedValue(new CourseApiError(403, "HTTP_ERROR", "x")),
        listCategories: jest.fn().mockRejectedValue(new Error("down")),
    });
    renderEditor({ api }, "/courses/new");
    expect(await screen.findByRole("alert")).toHaveTextContent("Categories could not be loaded.");
    await userEvent.type(screen.getByLabelText("Title"), "T");
    await userEvent.type(screen.getByLabelText("Description"), "D");
    await userEvent.click(screen.getByRole("button", { name: "Create course" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("You do not have permission");
    expect(screen.getByRole("button", { name: "Create course" })).toBeEnabled();
});

test("editing loads the course, saves details and manages objectives", async () => {
    const api = fakeApi();
    renderEditor({ api });

    expect(await screen.findByRole("heading", { name: "Edit: SQL Basics" })).toBeInTheDocument();
    expect(api.getCourse).toHaveBeenCalledWith("5");
    expect(screen.getByLabelText("Title")).toHaveValue("SQL Basics");

    await userEvent.clear(screen.getByLabelText("Title"));
    await userEvent.type(screen.getByLabelText("Title"), "SQL Deep Dive");
    await userEvent.click(screen.getByRole("button", { name: "Save course" }));
    expect(api.updateCourse).toHaveBeenCalledWith("5", { title: "SQL Deep Dive", description: "Query data.", categoryId: 3 });
    expect(await screen.findByRole("heading", { name: "Edit: SQL Deep Dive" })).toBeInTheDocument();
    expect(screen.getByRole("status")).toHaveTextContent("Course details saved.");

    await userEvent.type(screen.getByLabelText("New objective"), "Join tables");
    await userEvent.click(screen.getByRole("button", { name: "Add objective" }));
    expect(api.addObjective).toHaveBeenCalledWith("5", "Join tables");
    expect(await screen.findByText("Join tables")).toBeInTheDocument();
    expect(screen.getByLabelText("New objective")).toHaveValue("");

    await userEvent.click(screen.getByRole("button", { name: "Remove objective 1" }));
    expect(api.removeObjective).toHaveBeenCalledWith("5", 50);
    expect(await screen.findByText("Objective removed.")).toBeInTheDocument();
    expect(api.getCourse).toHaveBeenCalledTimes(2);
});

test("objective field checks blank and long text, and keeps text when the server refuses", async () => {
    const api = fakeApi({ addObjective: jest.fn().mockRejectedValue(new CourseApiError(0, "NETWORK_ERROR", "x")) });
    renderEditor({ api });
    await screen.findByRole("heading", { name: "Edit: SQL Basics" });

    await userEvent.click(screen.getByRole("button", { name: "Add objective" }));
    expect(screen.getByText("Enter an objective.")).toBeInTheDocument();
    await userEvent.click(screen.getByLabelText("New objective"));
    await userEvent.paste("o".repeat(1001));
    await userEvent.click(screen.getByRole("button", { name: "Add objective" }));
    expect(screen.getByText("Keep the objective under 1000 characters.")).toBeInTheDocument();

    await userEvent.clear(screen.getByLabelText("New objective"));
    await userEvent.type(screen.getByLabelText("New objective"), "Keep me");
    await userEvent.click(screen.getByRole("button", { name: "Add objective" }));
    expect(await screen.findByText(/Unable to reach the server/)).toBeInTheDocument();
    expect(screen.getByLabelText("New objective")).toHaveValue("Keep me");
});

test("prerequisites: only other, unused courses are offered; add and remove", async () => {
    const api = fakeApi();
    renderEditor({ api });
    await screen.findByRole("heading", { name: "Edit: SQL Basics" });

    const select = screen.getByLabelText("Prerequisite course");
    expect(await screen.findByRole("option", { name: "Spring" })).toBeInTheDocument();
    expect(screen.queryByRole("option", { name: "SQL Basics" })).not.toBeInTheDocument();
    expect(screen.queryByRole("option", { name: "Intro" })).not.toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Add prerequisite" })).toBeDisabled();

    await userEvent.selectOptions(select, "Spring");
    await userEvent.click(screen.getByRole("button", { name: "Add prerequisite" }));
    expect(api.addPrerequisite).toHaveBeenCalledWith("5", "9");
    expect(await screen.findByRole("button", { name: "Remove prerequisite Spring" })).toBeInTheDocument();

    await userEvent.click(screen.getByRole("button", { name: "Remove prerequisite Intro" }));
    expect(api.removePrerequisite).toHaveBeenCalledWith("5", 8);
});

test("a refused prerequisite shows the reason", async () => {
    const api = fakeApi({ addPrerequisite: jest.fn().mockRejectedValue(new CourseApiError(409, "PREREQUISITE_CYCLE", "x")) });
    renderEditor({ api });
    await screen.findByRole("option", { name: "Spring" });
    await userEvent.selectOptions(screen.getByLabelText("Prerequisite course"), "Spring");
    await userEvent.click(screen.getByRole("button", { name: "Add prerequisite" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("loop");
});

test("only an admin can assign a trainer, and the id must be a number", async () => {
    const api = fakeApi();
    const { unmount } = renderEditor({ api });
    await screen.findByRole("heading", { name: "Edit: SQL Basics" });
    expect(screen.getByText("No trainer assigned yet.")).toBeInTheDocument();
    expect(screen.queryByLabelText("Trainer user ID")).not.toBeInTheDocument();
    unmount();

    renderEditor({ api, isAdmin: true });
    await screen.findByRole("heading", { name: "Edit: SQL Basics" });
    await userEvent.type(screen.getByLabelText("Trainer user ID"), "abc");
    await userEvent.click(screen.getByRole("button", { name: "Assign trainer" }));
    expect(screen.getByRole("alert")).toHaveTextContent("Enter the trainer's user ID number.");

    await userEvent.clear(screen.getByLabelText("Trainer user ID"));
    await userEvent.type(screen.getByLabelText("Trainer user ID"), "7");
    await userEvent.click(screen.getByRole("button", { name: "Assign trainer" }));
    expect(api.assignTrainer).toHaveBeenCalledWith("5", "7");
    expect(await screen.findByText("Tina")).toBeInTheDocument();
    expect(screen.getByLabelText("Trainer user ID")).toHaveValue("");
});

test("an empty course shows helpful empty lists; a missing course shows a message", async () => {
    const empty = { ...course, objectives: [], prerequisites: [] };
    const api = fakeApi({ getCourse: jest.fn().mockResolvedValue(empty), searchCoursesPage: jest.fn().mockRejectedValue(new Error("x")) });
    const { unmount } = renderEditor({ api });
    expect(await screen.findByText(/No objectives yet/)).toBeInTheDocument();
    expect(screen.getByText("No prerequisites.")).toBeInTheDocument();
    unmount();

    renderEditor({ api: fakeApi({ getCourse: jest.fn().mockRejectedValue(new CourseApiError(404, "HTTP_ERROR", "x")) }) });
    expect(screen.getByRole("status")).toHaveTextContent("Loading course...");
    expect(await screen.findByRole("alert")).toHaveTextContent("no longer exists");
});

test("unknown errors get a general message", () => {
    expect(managementErrorMessage(new CourseApiError(500, "HTTP_ERROR", "x"))).toBe("Something went wrong. Please try again.");
    expect(managementErrorMessage(undefined)).toBe("Something went wrong. Please try again.");
});
