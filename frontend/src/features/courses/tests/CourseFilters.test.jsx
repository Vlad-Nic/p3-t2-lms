import { useState } from "react";
import { fireEvent, render, screen } from "@testing-library/react";
import CourseFilters from "../components/molecules/CourseFilters.jsx";

// Explicit control-test data, not the final shared category API contract.
const categories = [
    { id: 10, name: "Programming" },
    { id: 20, name: "Design" },
];

test("labels the category selector and renders the supplied options", () => {
    render(<CourseFilters categories={categories} value="10" onChange={jest.fn()} />);

    expect(screen.getByRole("combobox", { name: "Category" })).toHaveValue("10");
    expect(screen.getByRole("option", { name: "All categories" })).toHaveValue("");
    expect(screen.getByRole("option", { name: "Programming" })).toHaveValue("10");
    expect(screen.getByRole("option", { name: "Design" })).toHaveValue("20");
});

test("reports a selected category so the parent can update its value", () => {
    const onChange = jest.fn();
    function Parent() {
        const [categoryId, setCategoryId] = useState("");
        return (
            <CourseFilters
                categories={categories}
                value={categoryId}
                onChange={(value) => {
                    onChange(value);
                    setCategoryId(value);
                }}
            />
        );
    }
    render(<Parent />);

    const select = screen.getByRole("combobox", { name: "Category" });
    fireEvent.change(select, { target: { value: "20" } });

    expect(onChange).toHaveBeenCalledWith("20");
    expect(select).toHaveValue("20");
});

test("resets to all categories through the parent change callback", () => {
    const onChange = jest.fn();
    function Parent() {
        const [categoryId, setCategoryId] = useState("10");
        return (
            <CourseFilters
                categories={categories}
                value={categoryId}
                onChange={(value) => {
                    onChange(value);
                    setCategoryId(value);
                }}
            />
        );
    }
    render(<Parent />);

    const select = screen.getByRole("combobox", { name: "Category" });
    fireEvent.change(select, { target: { value: "" } });

    expect(onChange).toHaveBeenCalledWith("");
    expect(select).toHaveValue("");
    expect(screen.getByRole("option", { name: "All categories" }).selected).toBe(true);
});

test("reflects a value changed by the parent without emitting a change", () => {
    const onChange = jest.fn();
    const { rerender } = render(
        <CourseFilters categories={categories} value="10" onChange={onChange} />,
    );

    rerender(<CourseFilters categories={categories} value="20" onChange={onChange} />);

    expect(screen.getByRole("combobox", { name: "Category" })).toHaveValue("20");
    expect(onChange).not.toHaveBeenCalled();
});

test("supports no supplied categories without inventing options", () => {
    render(<CourseFilters categories={[]} value="" onChange={jest.fn()} />);

    expect(screen.getByRole("combobox", { name: "Category" })).toHaveValue("");
    expect(screen.getAllByRole("option")).toHaveLength(1);
    expect(screen.getByRole("option", { name: "All categories" }).selected).toBe(true);
});
