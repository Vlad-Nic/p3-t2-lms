import { fireEvent, render, screen } from "@testing-library/react";
import RatingInput from "../components/molecules/RatingInput.jsx";

test("offers five labelled choices and reports the picked value", () => {
    const onChange = jest.fn();
    render(<RatingInput value={null} onChange={onChange} />);

    expect(screen.getAllByRole("radio")).toHaveLength(5);
    fireEvent.click(screen.getByRole("radio", { name: "4 stars" }));
    expect(onChange).toHaveBeenCalledWith(4);
});

test("marks the current value as checked", () => {
    render(<RatingInput value={2} onChange={() => {}} />);

    expect(screen.getByRole("radio", { name: "2 stars" })).toBeChecked();
    expect(screen.getByRole("radio", { name: "1 star" })).not.toBeChecked();
});
