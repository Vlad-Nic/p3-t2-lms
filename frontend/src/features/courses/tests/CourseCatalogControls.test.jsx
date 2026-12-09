import { act, fireEvent, render, screen, waitFor } from "@testing-library/react";
import CourseCatalogPage from "../pages/CourseCatalogPage.jsx";

// These integration tests specify how the catalogue composes its controls.
// They compose the search, filters and list, but do not prove backend authorization.
// Recovered upload tests. Explicit injected data, not a live API/security filter.
const java = { id: 101, title: "Java Basics", description: "Learn Java." };
const react = { id: 102, title: "React Basics", description: "Learn React." };
const categories = [
    { id: 10, name: "Programming" },
    { id: 20, name: "Design" },
];

test("loads with the search query, shows empty matches and clears the query", async () => {
    const loadCourses = jest.fn()
        .mockResolvedValueOnce([java, react])
        .mockResolvedValueOnce([])
        .mockResolvedValueOnce([java, react]);
    render(<CourseCatalogPage loadCourses={loadCourses} categories={categories} />);
    expect(await screen.findAllByRole("article")).toHaveLength(2);
    expect(loadCourses).toHaveBeenLastCalledWith({ query: "", categoryId: "" });
    const search = screen.getByRole("searchbox", { name: "Search courses" });
    fireEvent.change(search, { target: { value: "No match" } });
    expect(screen.getByRole("status")).toHaveTextContent("Loading courses...");
    expect(await screen.findByText("No courses available.")).toBeInTheDocument();
    expect(loadCourses).toHaveBeenLastCalledWith({
        query: "No match", categoryId: "",
    });
    expect(search).toHaveValue("No match");
    fireEvent.click(screen.getByRole("button", { name: "Clear search" }));
    expect(await screen.findAllByRole("article")).toHaveLength(2);
    expect(loadCourses).toHaveBeenLastCalledWith({ query: "", categoryId: "" });
    expect(search).toHaveValue("");
});

test("selects and resets the category while preserving the search query", async () => {
    const loadCourses = jest.fn(({ categoryId }) =>
        Promise.resolve(categoryId === "10" ? [java] : [java, react]),
    );
    render(<CourseCatalogPage loadCourses={loadCourses} categories={categories} />);
    expect(await screen.findAllByRole("article")).toHaveLength(2);
    fireEvent.change(screen.getByRole("searchbox", { name: "Search courses" }), {
        target: { value: "Basics" },
    });
    await waitFor(() => expect(loadCourses).toHaveBeenLastCalledWith({
        query: "Basics", categoryId: "",
    }));
    const select = screen.getByRole("combobox", { name: "Category" });
    fireEvent.change(select, { target: { value: "10" } });
    await waitFor(() => expect(screen.getAllByRole("article")).toHaveLength(1));
    expect(loadCourses).toHaveBeenLastCalledWith({
        query: "Basics", categoryId: "10",
    });
    expect(select).toHaveValue("10");
    expect(screen.queryByRole("heading", { name: "React Basics" })).not.toBeInTheDocument();
    fireEvent.change(select, { target: { value: "" } });
    expect(await screen.findAllByRole("article")).toHaveLength(2);
    expect(loadCourses).toHaveBeenLastCalledWith({ query: "Basics", categoryId: "" });
    expect(screen.getByRole("searchbox", { name: "Search courses" })).toHaveValue("Basics");
});

test("retries failed results with the current query and category", async () => {
    const loadCourses = jest.fn()
        .mockResolvedValueOnce([java, react])
        .mockResolvedValueOnce([java])
        .mockRejectedValueOnce(new Error("Network unavailable"))
        .mockResolvedValueOnce([java]);
    render(<CourseCatalogPage loadCourses={loadCourses} categories={categories} />);
    expect(await screen.findAllByRole("article")).toHaveLength(2);
    fireEvent.change(screen.getByRole("searchbox", { name: "Search courses" }), {
        target: { value: "Java" },
    });
    await waitFor(() => expect(screen.getAllByRole("article")).toHaveLength(1));
    fireEvent.change(screen.getByRole("combobox", { name: "Category" }), {
        target: { value: "10" },
    });
    expect(await screen.findByRole("alert")).toBeInTheDocument();
    expect(screen.queryAllByRole("article")).toHaveLength(0);
    expect(screen.queryByText("No courses available.")).not.toBeInTheDocument();
    expect(screen.getByRole("searchbox", { name: "Search courses" })).toHaveValue("Java");
    expect(screen.getByRole("combobox", { name: "Category" })).toHaveValue("10");
    fireEvent.click(screen.getByRole("button", { name: "Retry" }));
    expect(
        await screen.findByRole("heading", { name: "Java Basics" }),
    ).toBeInTheDocument();
    expect(loadCourses).toHaveBeenCalledTimes(4);
    expect(loadCourses).toHaveBeenLastCalledWith({
        query: "Java", categoryId: "10",
    });
});

test("ignores an old search result after the query changes again", async () => {
    // Delay one search so the test can verify that its late result is ignored.
    let resolveOldSearch;
    const oldSearch = new Promise((resolve) => { resolveOldSearch = resolve; });
    const loadCourses = jest.fn(({ query }) => {
        if (query === "J") return oldSearch;
        return Promise.resolve(query === "Java" ? [java] : [java, react]);
    });
    render(<CourseCatalogPage loadCourses={loadCourses} categories={categories} />);
    expect(await screen.findAllByRole("article")).toHaveLength(2);
    const search = screen.getByRole("searchbox", { name: "Search courses" });
    fireEvent.change(search, { target: { value: "J" } });
    expect(screen.getByRole("status")).toBeInTheDocument();
    fireEvent.change(search, { target: { value: "Java" } });
    expect(
        await screen.findByRole("heading", { name: "Java Basics" }),
    ).toBeInTheDocument();
    await act(async () => { resolveOldSearch([react]); });
    expect(screen.getByRole("heading", { name: "Java Basics" })).toBeInTheDocument();
    expect(screen.queryByRole("heading", { name: "React Basics" })).not.toBeInTheDocument();
    expect(search).toHaveValue("Java");
});
