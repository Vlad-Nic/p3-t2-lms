import { render, screen } from "@testing-library/react";
import RatingStars from "../components/atoms/RatingStars.jsx";

test("shows filled stars for the rounded rating with an accessible label", () => {
    render(<RatingStars value={3.6} />);
    const stars = screen.getByRole("img", { name: "3.6 out of 5 stars" });
    expect(stars).toHaveTextContent("★★★★☆");
});

test("shows all empty stars for zero", () => {
    render(<RatingStars value={0} />);
    expect(screen.getByRole("img", { name: "0.0 out of 5 stars" })).toHaveTextContent("☆☆☆☆☆");
});

test("caps values outside the range", () => {
    render(<RatingStars value={9} />);
    expect(screen.getByRole("img")).toHaveTextContent("★★★★★");
});
