// Step 20: the trainer/admin "Manage courses" page. Fake API functions replace HTTP.
import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router-dom";
import ManageCoursesPage from "../pages/ManageCoursesPage.jsx";
import { CourseApiError } from "../services/courseApi.js";

const draft = { id: 1, title: "SQL Basics", description: "d", status: "DRAFT", category: { id: 3, name: "Data" }, trainer: { id: 7, displayName: "Tina" } };
const live = { id: 2, title: "Spring REST", description: "d", status: "PUBLISHED", category: null, trainer: null };
const old = { id: 3, title: "Old Java", description: "d", status: "ARCHIVED" };
const page = (items, extra = {}) => ({ items, page: 0, size: 20, totalElements: items.length, totalPages: 1, ...extra });

function renderPage(props) {
    return render(<MemoryRouter><ManageCoursesPage confirmDelete={() => true} {...props} /></MemoryRouter>);
}

test("limits management controls to permitted trainers and administrators", async () => {
    const listCourses = jest.fn().mockResolvedValue(page([draft, live, old]));
    const { unmount } = renderPage({ listCourses });

    const draftRow = (await screen.findByText("SQL Basics")).closest("tr");
    expect(within(draftRow).getByText("Data")).toBeInTheDocument();
    expect(within(draftRow).getByRole("button", { name: "Publish SQL Basics" })).toBeInTheDocument();
    expect(within(draftRow).getByRole("button", { name: "Delete SQL Basics" })).toBeInTheDocument();
    expect(within(draftRow).getByRole("link", { name: "Edit SQL Basics" })).toHaveAttribute("href", "/courses/1/edit");

    const liveRow = screen.getByText("Spring REST").closest("tr");
    expect(within(liveRow).getByText("Not assigned")).toBeInTheDocument();
    expect(within(liveRow).getByRole("button", { name: "Archive Spring REST" })).toBeInTheDocument();
    expect(within(liveRow).queryByRole("button", { name: /Delete/ })).not.toBeInTheDocument();

    const oldRow = screen.getByText("Old Java").closest("tr");
    expect(within(oldRow).queryByRole("button", { name: /Publish|Archive/ })).not.toBeInTheDocument();
    // Only an admin sees the categories link.
    expect(screen.queryByRole("link", { name: "Manage categories" })).not.toBeInTheDocument();
    unmount();

    renderPage({ listCourses, isAdmin: true });
    expect(await screen.findByRole("link", { name: "Manage categories" })).toHaveAttribute("href", "/courses/categories");
    expect(listCourses).toHaveBeenCalledWith({ page: 0, size: 20 });
});

test("refreshes the course list after successful publish, archive and soft deletion", async () => {
    const listCourses = jest.fn()
        .mockResolvedValueOnce(page([draft, live, old]))
        .mockResolvedValueOnce(page([{ ...draft, status: "PUBLISHED" }, live, old]))
        .mockResolvedValueOnce(page([{ ...draft, status: "PUBLISHED" }, { ...live, status: "ARCHIVED" }, old]))
        .mockResolvedValue(page([{ ...draft, status: "PUBLISHED" }, { ...live, status: "ARCHIVED" }]));
    const publishCourse = jest.fn().mockResolvedValue({});
    const archiveCourse = jest.fn().mockResolvedValue({});
    const deleteCourse = jest.fn().mockResolvedValue(undefined);
    renderPage({ listCourses, publishCourse, archiveCourse, deleteCourse });

    await userEvent.click(await screen.findByRole("button", { name: "Publish SQL Basics" }));
    expect(await screen.findByRole("status")).toHaveTextContent('"SQL Basics" was published.');
    expect(publishCourse).toHaveBeenCalledWith(1);
    expect(await screen.findByRole("button", { name: "Archive SQL Basics" })).toBeInTheDocument();

    await userEvent.click(screen.getByRole("button", { name: "Archive Spring REST" }));
    expect(archiveCourse).toHaveBeenCalledWith(2);
    await userEvent.click(await screen.findByRole("button", { name: "Delete Old Java" }));
    expect(deleteCourse).toHaveBeenCalledWith(3);
    expect(await screen.findByText('"Old Java" was deleted.')).toBeInTheDocument();
    expect(screen.queryByText("Old Java")).not.toBeInTheDocument();
    expect(listCourses).toHaveBeenCalledTimes(4);
});

test("explains why a change was refused and does nothing when delete is not confirmed", async () => {
    const listCourses = jest.fn().mockResolvedValue(page([draft]));
    const publishCourse = jest.fn().mockRejectedValue(new CourseApiError(409, "COURSE_NOT_READY", "x"));
    const deleteCourse = jest.fn();
    renderPage({ listCourses, publishCourse, deleteCourse, confirmDelete: () => false });

    await userEvent.click(await screen.findByRole("button", { name: "Publish SQL Basics" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("can't be published yet");

    await userEvent.click(screen.getByRole("button", { name: "Delete SQL Basics" }));
    expect(deleteCourse).not.toHaveBeenCalled();
});

test("shows an empty message, a retry after a load error, and pages through results", async () => {
    const listCourses = jest.fn()
        .mockRejectedValueOnce(new Error("down"))
        .mockResolvedValueOnce(page([draft], { totalElements: 25, totalPages: 2 }))
        .mockResolvedValueOnce(page([], { page: 1 }));
    renderPage({ listCourses });

    expect(await screen.findByText("Courses could not be loaded.")).toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: "Retry" }));
    expect(await screen.findByText("Page 1 of 2")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Previous" })).toBeDisabled();

    await userEvent.click(screen.getByRole("button", { name: "Next" }));
    expect(await screen.findByText(/You have no courses yet/)).toBeInTheDocument();
    expect(listCourses).toHaveBeenLastCalledWith({ page: 1, size: 20 });
});

test("Previous goes back a page", async () => {
    const listCourses = jest.fn().mockResolvedValue(page([draft], { totalElements: 25, totalPages: 2 }));
    renderPage({ listCourses });
    await userEvent.click(await screen.findByRole("button", { name: "Next" }));
    await userEvent.click(await screen.findByRole("button", { name: "Previous" }));
    expect(listCourses).toHaveBeenLastCalledWith({ page: 0, size: 20 });
});
