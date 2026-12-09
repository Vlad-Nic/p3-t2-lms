// Step 20: CourseForm checks the same limits as the server before sending.
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import CourseForm from "../components/organisms/CourseForm.jsx";

const categories = [{ id: 3, name: "Data" }, { id: 4, name: "Design" }];

test("blocks blank fields and a title over 200 characters", async () => {
    const onSubmit = jest.fn();
    render(<CourseForm categories={categories} onSubmit={onSubmit} />);

    await userEvent.click(screen.getByRole("button", { name: "Save course" }));
    expect(screen.getByText("Enter a title.")).toBeInTheDocument();
    expect(screen.getByText("Enter a description.")).toBeInTheDocument();
    expect(screen.getByLabelText("Title")).toHaveAttribute("aria-invalid", "true");

    await userEvent.click(screen.getByLabelText("Title"));
    await userEvent.paste("t".repeat(201));
    await userEvent.click(screen.getByRole("button", { name: "Save course" }));
    expect(screen.getByText("Keep the title under 200 characters.")).toBeInTheDocument();
    expect(onSubmit).not.toHaveBeenCalled();
});

test("sends trimmed values and the category as a number (or null)", async () => {
    const onSubmit = jest.fn();
    render(<CourseForm categories={categories} onSubmit={onSubmit} submitLabel="Create course" />);

    await userEvent.type(screen.getByLabelText("Title"), "  SQL Basics ");
    await userEvent.type(screen.getByLabelText("Description"), "Query data.");
    await userEvent.click(screen.getByRole("button", { name: "Create course" }));
    expect(onSubmit).toHaveBeenLastCalledWith({ title: "SQL Basics", description: "Query data.", categoryId: null });

    await userEvent.selectOptions(screen.getByLabelText("Category"), "Design");
    await userEvent.click(screen.getByRole("button", { name: "Create course" }));
    expect(onSubmit).toHaveBeenLastCalledWith({ title: "SQL Basics", description: "Query data.", categoryId: 4 });
});

test("starts from an existing course and shows Saving... while busy", () => {
    render(<CourseForm categories={categories} onSubmit={jest.fn()} saving
                       initialCourse={{ title: "Old", description: "Desc", category: { id: 3, name: "Data" } }} />);
    expect(screen.getByLabelText("Title")).toHaveValue("Old");
    expect(screen.getByLabelText("Category")).toHaveValue("3");
    expect(screen.getByRole("button", { name: "Saving..." })).toBeDisabled();
});
