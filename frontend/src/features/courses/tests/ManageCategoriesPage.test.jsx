// Step 20: the admin "Manage categories" page. Fake API functions replace HTTP.
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router-dom";
import ManageCategoriesPage from "../pages/ManageCategoriesPage.jsx";
import { CourseApiError } from "../services/courseApi.js";

const data = { id: 1, name: "Data" };
const design = { id: 2, name: "Design" };
const page = (items) => ({ items, page: 0, size: 100, totalElements: items.length, totalPages: 1 });

function renderPage(props) {
    return render(<MemoryRouter><ManageCategoriesPage confirmDelete={() => true} {...props} /></MemoryRouter>);
}

test("validates category changes and restricts management controls", async () => {
    const listCategories = jest.fn()
        .mockResolvedValueOnce(page([data]))
        .mockResolvedValue(page([data, design]));
    const createCategory = jest.fn().mockResolvedValue(design);
    renderPage({ listCategories, createCategory });

    expect(await screen.findByText("Data")).toBeInTheDocument();
    expect(listCategories).toHaveBeenCalledWith({ page: 0, size: 100 });

    // Blank name: caught before any request.
    await userEvent.click(screen.getByRole("button", { name: "Add category" }));
    expect(screen.getByRole("alert")).toHaveTextContent("Enter a category name.");
    expect(createCategory).not.toHaveBeenCalled();

    await userEvent.type(screen.getByLabelText("Name"), "  Design ");
    await userEvent.click(screen.getByRole("button", { name: "Add category" }));
    expect(createCategory).toHaveBeenCalledWith({ name: "Design", description: null });
    expect(await screen.findByText('"Design" was added.')).toBeInTheDocument();
    expect(await screen.findByRole("button", { name: "Rename Design" })).toBeInTheDocument();
    expect(screen.getByLabelText("Name")).toHaveValue("");
});

test("shows linked-course conflicts and refreshes after successful changes", async () => {
    const listCategories = jest.fn()
        .mockResolvedValueOnce(page([data]))
        .mockResolvedValue(page([{ id: 1, name: "Data science" }]));
    const deleteCategory = jest.fn().mockRejectedValue(new CourseApiError(409, "CATEGORY_IN_USE", "x"));
    const updateCategory = jest.fn().mockResolvedValue({ id: 1, name: "Data science" });
    renderPage({ listCategories, deleteCategory, updateCategory });

    await userEvent.click(await screen.findByRole("button", { name: "Delete Data" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("still used by a course");
    expect(listCategories).toHaveBeenCalledTimes(1);

    await userEvent.click(screen.getByRole("button", { name: "Rename Data" }));
    const nameBox = screen.getAllByLabelText("Name")[1];
    await userEvent.clear(nameBox);
    await userEvent.type(nameBox, "Data science");
    await userEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(updateCategory).toHaveBeenCalledWith(1, { name: "Data science", description: null });
    expect(await screen.findByText('"Data science" was saved.')).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Rename Data science" })).toBeInTheDocument();
});

test("cancel closes the rename form, and a duplicate name keeps the typed text", async () => {
    const listCategories = jest.fn().mockResolvedValue(page([data]));
    const createCategory = jest.fn().mockRejectedValue(new CourseApiError(409, "CATEGORY_EXISTS", "x"));
    renderPage({ listCategories, createCategory });

    await userEvent.click(await screen.findByRole("button", { name: "Rename Data" }));
    await userEvent.click(screen.getByRole("button", { name: "Cancel" }));
    expect(screen.getByRole("button", { name: "Rename Data" })).toBeInTheDocument();

    await userEvent.type(screen.getByLabelText("Name"), "Data");
    await userEvent.click(screen.getByRole("button", { name: "Add category" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("already exists");
    expect(screen.getByLabelText("Name")).toHaveValue("Data");
});

test("shows a retry after a load error and an empty message", async () => {
    const listCategories = jest.fn().mockRejectedValueOnce(new Error("down")).mockResolvedValue(page([]));
    renderPage({ listCategories });
    expect(await screen.findByText("Categories could not be loaded.")).toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: "Retry" }));
    expect(await screen.findByText("No categories yet.")).toBeInTheDocument();
});

test("does not delete when the admin cancels the confirmation", async () => {
    const deleteCategory = jest.fn();
    renderPage({ listCategories: jest.fn().mockResolvedValue(page([data])), deleteCategory, confirmDelete: () => false });
    await userEvent.click(await screen.findByRole("button", { name: "Delete Data" }));
    expect(deleteCategory).not.toHaveBeenCalled();
});

test("CategoryForm length checks", async () => {
    renderPage({ listCategories: jest.fn().mockResolvedValue(page([])) });
    await screen.findByText("No categories yet.");
    await userEvent.click(screen.getByLabelText("Name"));
    await userEvent.paste("x".repeat(101));
    await userEvent.click(screen.getByRole("button", { name: "Add category" }));
    expect(screen.getByRole("alert")).toHaveTextContent("under 100");

    await userEvent.clear(screen.getByLabelText("Name"));
    await userEvent.type(screen.getByLabelText("Name"), "Ok");
    await userEvent.click(screen.getByLabelText("Description"));
    await userEvent.paste("y".repeat(1001));
    await userEvent.click(screen.getByRole("button", { name: "Add category" }));
    expect(screen.getByRole("alert")).toHaveTextContent("under 1000");
});
