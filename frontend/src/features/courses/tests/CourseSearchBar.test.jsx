import { useState } from "react";
import { fireEvent, render, screen } from "@testing-library/react";
import CourseSearchBar from "../components/molecules/CourseSearchBar.jsx";

test("labels the search field and displays the supplied value", () => {
    render(<CourseSearchBar value="Java" onChange={jest.fn()} />);

    expect(
        screen.getByRole("searchbox", { name: "Search courses" }),
    ).toHaveValue("Java");
});

test("reports typed text so the parent can update the controlled value", () => {
    const onChange = jest.fn();
    function Parent() {
        const [query, setQuery] = useState("");
        return (
            <CourseSearchBar
                value={query}
                onChange={(value) => {
                    onChange(value);
                    setQuery(value);
                }}
            />
        );
    }
    render(<Parent />);

    const input = screen.getByRole("searchbox", { name: "Search courses" });
    fireEvent.change(input, { target: { value: "Java" } });

    expect(onChange).toHaveBeenCalledWith("Java");
    expect(input).toHaveValue("Java");
});

test("clears the query without submitting a containing form", () => {
    const onSubmit = jest.fn((event) => event.preventDefault());
    const onChange = jest.fn();
    function Parent() {
        const [query, setQuery] = useState("Java");
        return (
            <form onSubmit={onSubmit}>
                <CourseSearchBar
                    value={query}
                    onChange={(value) => {
                        onChange(value);
                        setQuery(value);
                    }}
                />
            </form>
        );
    }
    render(<Parent />);

    const clear = screen.getByRole("button", { name: "Clear search" });
    expect(clear).toHaveAttribute("type", "button");
    fireEvent.click(clear);

    expect(onChange).toHaveBeenCalledWith("");
    expect(screen.getByRole("searchbox", { name: "Search courses" })).toHaveValue("");
    expect(clear).toBeDisabled();
    expect(onSubmit).not.toHaveBeenCalled();
});

test("reflects parent value changes without emitting a change", () => {
    const onChange = jest.fn();
    const { rerender } = render(
        <CourseSearchBar value="Java" onChange={onChange} />,
    );

    rerender(<CourseSearchBar value="" onChange={onChange} />);

    expect(screen.getByRole("searchbox", { name: "Search courses" })).toHaveValue("");
    expect(screen.getByRole("button", { name: "Clear search" })).toBeDisabled();
    expect(onChange).not.toHaveBeenCalled();
});
