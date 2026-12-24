// Project 3: the course pages working with the shapes course-service really sends.
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router-dom";
import { createCourseApi } from "../services/courseApi.js";
import CourseEditorPage from "../pages/CourseEditorPage.jsx";
import ManageCoursesPage from "../pages/ManageCoursesPage.jsx";

const ID = "21000000-0000-4000-8000-000000000001";
const CATEGORY = "11000000-0000-4000-8000-000000000001";
const TRAINER = "20000000-0000-4000-8000-000000000001";
const fromServer = {
    id: ID, title: "Spring Boot", description: "Build services.", categoryId: CATEGORY,
    categoryName: "Java", trainerId: TRAINER, status: "DRAFT", level: "INTERMEDIATE",
    publishedAt: null, version: 3,
};
const page = (content) => ({ content, page: 0, size: 20, totalElements: content.length, totalPages: 1 });
const apiReturning = (body) => createCourseApi({ client: { request: jest.fn().mockResolvedValue(body) } });

test("reads content, UUIDs and the flat category fields", async () => {
    const result = await apiReturning(page([fromServer])).listManageableCourses();
    expect(result.items[0]).toMatchObject({
        id: ID, category: { id: CATEGORY, name: "Java" }, trainerId: TRAINER, isActive: true,
    });
});

test("accepts a course without a category", async () => {
    const api = apiReturning({ ...fromServer, categoryId: null, categoryName: null });
    await expect(api.getCourse(ID)).resolves.toMatchObject({ category: null });
});

test("the manage table shows the category name and trainer ID", async () => {
    const api = apiReturning(page([fromServer]));
    render(<MemoryRouter><ManageCoursesPage listCourses={api.listManageableCourses} /></MemoryRouter>);
    expect(await screen.findByText("Java")).toBeInTheDocument();
    expect(screen.getByText(TRAINER)).toBeInTheDocument();
});

test("saving an edit keeps the UUID category and sends version and level", async () => {
    const course = await apiReturning(fromServer).getCourse(ID);
    const api = {
        listCategories: jest.fn().mockResolvedValue({ items: [{ id: CATEGORY, name: "Java" }] }),
        searchCoursesPage: jest.fn().mockResolvedValue({ items: [] }),
        getCourse: jest.fn().mockResolvedValue(course),
        updateCourse: jest.fn().mockResolvedValue({ ...course, version: 4 }),
    };
    render(<MemoryRouter><CourseEditorPage courseId={ID} isAdmin api={api} /></MemoryRouter>);
    await userEvent.click(await screen.findByRole("button", { name: "Save course" }));

    expect(api.updateCourse).toHaveBeenCalledWith(ID, {
        title: "Spring Boot", description: "Build services.", categoryId: CATEGORY,
        version: 3, level: "INTERMEDIATE",
    });
    // course-service has none of these yet, so the page does not offer them.
    expect(screen.queryByRole("heading", { name: "Objectives" })).not.toBeInTheDocument();
    expect(screen.queryByRole("form", { name: "Assign trainer" })).not.toBeInTheDocument();
});