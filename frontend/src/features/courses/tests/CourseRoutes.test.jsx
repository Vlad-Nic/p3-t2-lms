// Step 18: the /courses and /courses/:courseId routes, links between them,
// and the extra course details. Fake loaders replace the HTTP calls.
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import CourseCatalogRoute from "../pages/CourseCatalogRoute.jsx";
import CourseDetailsRoute from "../pages/CourseDetailsRoute.jsx";
import CourseCard from "../components/organisms/CourseCard.jsx";

const javaBasics = {
    id: 1,
    title: "Java Basics",
    description: "Variables and loops.",
    category: { id: 3, name: "Java" },
    trainer: { id: 7, displayName: "Tina Turner" },
};

const springDetails = {
    id: 2,
    title: "Spring REST",
    description: "Build APIs.",
    category: { id: 3, name: "Java" },
    trainer: { id: 7, displayName: "Tina Turner" },
    objectives: [
        { id: 10, position: 1, text: "Build a controller" },
        { id: 11, position: 2, text: "Use JPA" },
    ],
    prerequisites: [{ id: 1, title: "Java Basics" }],
};

function renderApp(path, { listCategories, loadCourses, loadCourse }) {
    return render(
        <MemoryRouter initialEntries={[path]}>
            <Routes>
                <Route path="/courses" element={
                    <CourseCatalogRoute listCategories={listCategories} loadCourses={loadCourses} />} />
                <Route path="/courses/:courseId" element={<CourseDetailsRoute loadCourse={loadCourse} />} />
            </Routes>
        </MemoryRouter>,
    );
}

test("the catalogue loads categories into the filter and links each course to its details", async () => {
    const listCategories = jest.fn().mockResolvedValue({ items: [{ id: 3, name: "Java" }] });
    const loadCourses = jest.fn().mockResolvedValue([javaBasics]);
    const loadCourse = jest.fn().mockResolvedValue({ ...javaBasics, objectives: [], prerequisites: [] });

    renderApp("/courses", { listCategories, loadCourses, loadCourse });

    expect(await screen.findByRole("option", { name: "Java" })).toBeInTheDocument();
    expect(listCategories).toHaveBeenCalledWith({ page: 0, size: 100 });
    expect(screen.getByText("Java · Tina Turner")).toBeInTheDocument();

    await userEvent.click(await screen.findByRole("link", { name: "Java Basics" }));

    expect(await screen.findByRole("heading", { level: 1, name: "Java Basics" })).toBeInTheDocument();
    expect(loadCourse).toHaveBeenCalledWith("1");
});

test("the catalogue still works when categories cannot be loaded", async () => {
    const listCategories = jest.fn().mockRejectedValue(new Error("offline"));
    const loadCourses = jest.fn().mockResolvedValue([javaBasics]);

    renderApp("/courses", { listCategories, loadCourses });

    expect(await screen.findByRole("note")).toHaveTextContent("Categories could not be loaded");
    expect(await screen.findByRole("heading", { level: 2, name: "Java Basics" })).toBeInTheDocument();
    expect(screen.getAllByRole("option")).toHaveLength(1);
});

test("the details page shows category, trainer, objectives in order and prerequisites", async () => {
    const loadCourse = jest.fn().mockResolvedValue(springDetails);

    renderApp("/courses/2", { loadCourse });

    expect(await screen.findByRole("heading", { level: 1, name: "Spring REST" })).toBeInTheDocument();
    expect(screen.getByText("Category: Java")).toBeInTheDocument();
    expect(screen.getByText("Trainer: Tina Turner")).toBeInTheDocument();
    const objectives = screen.getByRole("region", { name: "Objectives" });
    expect(objectives.querySelectorAll("li")[0]).toHaveTextContent("Build a controller");
    expect(objectives.querySelectorAll("li")[1]).toHaveTextContent("Use JPA");
    expect(screen.getByRole("region", { name: "Prerequisites" })).toHaveTextContent("Java Basics");
});

test("the details page leaves out empty sections and links back to the catalogue", async () => {
    const draft = { id: 5, title: "Draft", description: "Not ready.", objectives: [], prerequisites: [] };
    const listCategories = jest.fn().mockResolvedValue({ items: [] });
    const loadCourses = jest.fn().mockResolvedValue([]);

    renderApp("/courses/5", { listCategories, loadCourses, loadCourse: jest.fn().mockResolvedValue(draft) });

    expect(await screen.findByRole("heading", { level: 1, name: "Draft" })).toBeInTheDocument();
    expect(screen.queryByRole("region", { name: "Objectives" })).not.toBeInTheDocument();
    expect(screen.queryByText(/Trainer:/)).not.toBeInTheDocument();

    await userEvent.click(screen.getByRole("link", { name: "Back to the catalogue" }));
    expect(await screen.findByRole("heading", { level: 1, name: "Course catalogue" })).toBeInTheDocument();
});

test("a card without category or trainer shows no extra line", () => {
    render(<CourseCard course={{ id: 9, title: "Plain", description: "Only text." }} />);

    expect(screen.getByRole("article").querySelectorAll("p")).toHaveLength(1);
});
