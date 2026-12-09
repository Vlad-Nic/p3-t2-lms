// Step 22 (written first, TDD "red"): the catalogue pages through results with
// Previous / Next. The page loader gets the server's page envelope
// { items, page, size, totalElements, totalPages } from GET /api/v1/courses.
import { fireEvent, render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import CourseCatalogPage from "../pages/CourseCatalogPage.jsx";
import CourseCatalogRoute from "../pages/CourseCatalogRoute.jsx";

const PAGE_SIZE = 12;

// Builds a fake server page: courses numbered from page * PAGE_SIZE + 1.
function fakePage(page, totalElements, title = "Course") {
    const start = page * PAGE_SIZE;
    const count = Math.max(0, Math.min(PAGE_SIZE, totalElements - start));
    return {
        items: Array.from({ length: count }, (_, i) => ({
            id: start + i + 1,
            title: `${title} ${start + i + 1}`,
            description: "About this course.",
        })),
        page,
        size: PAGE_SIZE,
        totalElements,
        totalPages: Math.ceil(totalElements / PAGE_SIZE),
    };
}

test("asks the server for the first page with the search and category", async () => {
    const loadCoursesPage = jest.fn().mockResolvedValue(fakePage(0, 3));
    render(<CourseCatalogPage loadCoursesPage={loadCoursesPage} />);
    expect(await screen.findAllByRole("article")).toHaveLength(3);
    expect(loadCoursesPage).toHaveBeenCalledWith({ query: "", categoryId: "", page: 0, size: PAGE_SIZE });
});

test("hides the page controls when everything fits on one page", async () => {
    render(<CourseCatalogPage loadCoursesPage={jest.fn().mockResolvedValue(fakePage(0, 3))} />);
    await screen.findAllByRole("article");
    expect(screen.queryByRole("navigation", { name: "Catalogue pages" })).not.toBeInTheDocument();
});

test("moves to the next and previous page and shows where you are", async () => {
    const loadCoursesPage = jest.fn(({ page }) => Promise.resolve(fakePage(page, 30)));
    render(<CourseCatalogPage loadCoursesPage={loadCoursesPage} />);

    expect(await screen.findByText("Page 1 of 3 (30 courses)")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Previous page" })).toBeDisabled();

    fireEvent.click(screen.getByRole("button", { name: "Next page" }));
    expect(await screen.findByText("Page 2 of 3 (30 courses)")).toBeInTheDocument();
    expect(screen.getByRole("heading", { name: "Course 13" })).toBeInTheDocument();
    expect(loadCoursesPage).toHaveBeenLastCalledWith({ query: "", categoryId: "", page: 1, size: PAGE_SIZE });

    fireEvent.click(screen.getByRole("button", { name: "Next page" }));
    expect(await screen.findByText("Page 3 of 3 (30 courses)")).toBeInTheDocument();
    expect(screen.getAllByRole("article")).toHaveLength(6);
    expect(screen.getByRole("button", { name: "Next page" })).toBeDisabled();

    fireEvent.click(screen.getByRole("button", { name: "Previous page" }));
    expect(await screen.findByText("Page 2 of 3 (30 courses)")).toBeInTheDocument();
});

test("a new search starts again from the first page", async () => {
    const loadCoursesPage = jest.fn(({ page }) => Promise.resolve(fakePage(page, 30)));
    render(<CourseCatalogPage loadCoursesPage={loadCoursesPage} />);
    await screen.findByText("Page 1 of 3 (30 courses)");
    fireEvent.click(screen.getByRole("button", { name: "Next page" }));
    await screen.findByText("Page 2 of 3 (30 courses)");

    fireEvent.change(screen.getByRole("searchbox", { name: "Search courses" }), {
        target: { value: "java" },
    });
    expect(await screen.findByText("Page 1 of 3 (30 courses)")).toBeInTheDocument();
    expect(loadCoursesPage).toHaveBeenLastCalledWith({ query: "java", categoryId: "", page: 0, size: PAGE_SIZE });
});

test("changing the category also starts again from the first page", async () => {
    const loadCoursesPage = jest.fn(({ page }) => Promise.resolve(fakePage(page, 30)));
    render(
        <CourseCatalogPage
            loadCoursesPage={loadCoursesPage}
            categories={[{ id: 10, name: "Programming" }]}
        />,
    );
    await screen.findByText("Page 1 of 3 (30 courses)");
    fireEvent.click(screen.getByRole("button", { name: "Next page" }));
    await screen.findByText("Page 2 of 3 (30 courses)");

    fireEvent.change(screen.getByRole("combobox"), { target: { value: "10" } });
    expect(await screen.findByText("Page 1 of 3 (30 courses)")).toBeInTheDocument();
    expect(loadCoursesPage).toHaveBeenLastCalledWith({ query: "", categoryId: "10", page: 0, size: PAGE_SIZE });
});

test("an empty result shows the empty message and no page controls", async () => {
    render(<CourseCatalogPage loadCoursesPage={jest.fn().mockResolvedValue(fakePage(0, 0))} />);
    expect(await screen.findByText("No courses available.")).toBeInTheDocument();
    expect(screen.queryByRole("navigation", { name: "Catalogue pages" })).not.toBeInTheDocument();
});

test("a failed page shows Retry, and Retry asks for the same page again", async () => {
    const loadCoursesPage = jest.fn()
        .mockResolvedValueOnce(fakePage(0, 30))
        .mockRejectedValueOnce(new Error("Network unavailable"))
        .mockResolvedValueOnce(fakePage(1, 30));
    render(<CourseCatalogPage loadCoursesPage={loadCoursesPage} />);
    await screen.findByText("Page 1 of 3 (30 courses)");

    fireEvent.click(screen.getByRole("button", { name: "Next page" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("Unable to load courses. Please try again.");
    expect(screen.queryByRole("navigation", { name: "Catalogue pages" })).not.toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "Retry" }));
    expect(await screen.findByText("Page 2 of 3 (30 courses)")).toBeInTheDocument();
    expect(loadCoursesPage.mock.calls[2][0]).toEqual({ query: "", categoryId: "", page: 1, size: PAGE_SIZE });
});

test.each([
    ["no items array", { page: 0, size: PAGE_SIZE, totalElements: 1, totalPages: 1 }],
    ["a bad course", { ...fakePage(0, 1), items: [{ id: 1, title: "No description" }] }],
    ["a missing page count", { items: [], page: 0, size: PAGE_SIZE, totalElements: 0 }],
])("treats a page with %s as an error", async (_label, result) => {
    render(<CourseCatalogPage loadCoursesPage={jest.fn().mockResolvedValue(result)} />);
    expect(await screen.findByRole("alert")).toBeInTheDocument();
    expect(screen.queryAllByRole("article")).toHaveLength(0);
});

// The /courses route uses the page loader by default (real app path).
test("the /courses route pages through the server results", async () => {
    const loadCoursesPage = jest.fn(({ page }) => Promise.resolve(fakePage(page, 13)));
    render(
        <MemoryRouter>
            <CourseCatalogRoute
                listCategories={jest.fn().mockResolvedValue({ items: [] })}
                loadCoursesPage={loadCoursesPage}
            />
        </MemoryRouter>,
    );
    expect(await screen.findByText("Page 1 of 2 (13 courses)")).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Next page" }));
    expect(await screen.findByRole("heading", { name: "Course 13" })).toBeInTheDocument();
});
