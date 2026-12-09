import { render, screen } from "@testing-library/react";
import CourseRatingSummary from "../components/organisms/CourseRatingSummary.jsx";

test("shows loading while the rating request is pending", () => {
    render(<CourseRatingSummary courseId={1} loadRating={() => new Promise(() => {})} />);
    expect(screen.getByRole("status")).toHaveTextContent("Loading rating...");
});

test("shows the average and review count", async () => {
    const loadRating = jest.fn().mockResolvedValue({ courseId: 1, averageRating: 4.5, reviewCount: 2 });
    render(<CourseRatingSummary courseId={1} loadRating={loadRating} />);

    expect(await screen.findByText(/4\.5 \(2 reviews\)/)).toBeInTheDocument();
    expect(screen.getByRole("img", { name: "4.5 out of 5 stars" })).toBeInTheDocument();
    expect(loadRating).toHaveBeenCalledWith(1);
});

test("uses singular wording for one review", async () => {
    const loadRating = jest.fn().mockResolvedValue({ courseId: 1, averageRating: 5, reviewCount: 1 });
    render(<CourseRatingSummary courseId={1} loadRating={loadRating} />);

    expect(await screen.findByText(/5\.0 \(1 review\)/)).toBeInTheDocument();
});

test("shows a message when there are no reviews", async () => {
    const loadRating = jest.fn().mockResolvedValue({ courseId: 1, averageRating: 0, reviewCount: 0 });
    render(<CourseRatingSummary courseId={1} loadRating={loadRating} />);

    expect(await screen.findByText(/No reviews yet/)).toBeInTheDocument();
});

test("shows an error when the rating cannot be loaded", async () => {
    const loadRating = jest.fn().mockRejectedValue(new Error("down"));
    render(<CourseRatingSummary courseId={1} loadRating={loadRating} />);

    expect(await screen.findByRole("alert")).toHaveTextContent("Unable to load the course rating.");
});
