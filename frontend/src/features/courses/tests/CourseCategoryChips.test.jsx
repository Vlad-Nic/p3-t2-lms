// Step 25: category quick-pick chips next to the Category select.
import { useState } from "react";
import { fireEvent, render, screen } from "@testing-library/react";
import CourseFilters from "../components/molecules/CourseFilters.jsx";

const categories = [
    { id: 10, name: "Programming" },
    { id: 20, name: "Design" },
];

function Parent({ onChange = () => {} }) {
    const [value, setValue] = useState("");
    return (
        <CourseFilters
            categories={categories}
            value={value}
            onChange={(next) => {
                onChange(next);
                setValue(next);
            }}
        />
    );
}

test("shows one chip per category, none pressed at first", () => {
    render(<Parent />);
    const chips = screen.getByRole("list", { name: "Quick category filters" });
    expect(chips).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Programming" })).toHaveAttribute("aria-pressed", "false");
    expect(screen.getByRole("button", { name: "Design" })).toHaveAttribute("aria-pressed", "false");
});

test("pressing a chip selects that category in the select too", () => {
    const onChange = jest.fn();
    render(<Parent onChange={onChange} />);
    fireEvent.click(screen.getByRole("button", { name: "Design" }));
    expect(onChange).toHaveBeenLastCalledWith("20");
    expect(screen.getByRole("button", { name: "Design" })).toHaveAttribute("aria-pressed", "true");
    expect(screen.getByRole("combobox", { name: "Category" })).toHaveValue("20");
});

test("pressing the selected chip again shows all categories", () => {
    const onChange = jest.fn();
    render(<Parent onChange={onChange} />);
    fireEvent.click(screen.getByRole("button", { name: "Programming" }));
    fireEvent.click(screen.getByRole("button", { name: "Programming" }));
    expect(onChange).toHaveBeenLastCalledWith("");
    expect(screen.getByRole("combobox", { name: "Category" })).toHaveValue("");
});

test("no chips are shown when there are no categories", () => {
    render(<CourseFilters categories={[]} value="" onChange={jest.fn()} />);
    expect(screen.queryByRole("list", { name: "Quick category filters" })).not.toBeInTheDocument();
});
