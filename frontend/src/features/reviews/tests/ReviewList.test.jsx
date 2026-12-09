import { render, screen } from "@testing-library/react";
import ReviewList from "../components/organisms/ReviewList.jsx";

const reviews = [
    { id: 2, rating: 5, content: "Loved it", createdAt: "2026-12-02T10:00:00Z" },
    { id: 1, rating: 3, content: null, createdAt: "2026-12-01T10:00:00Z" },
];

test("shows loading while the reviews request is pending", () => {
    render(<ReviewList courseId={1} loadReviews={() => new Promise(() => {})} />);
    expect(screen.getByRole("status")).toHaveTextContent("Loading reviews...");
});

test("lists each review with its stars and text", async () => {
    const loadReviews = jest.fn().mockResolvedValue(reviews);
    render(<ReviewList courseId={1} loadReviews={loadReviews} />);

    const list = await screen.findByRole("list", { name: "Course reviews" });
    expect(list.querySelectorAll("li")).toHaveLength(2);
    expect(screen.getByText("Loved it")).toBeInTheDocument();
    expect(screen.getByRole("img", { name: "5.0 out of 5 stars" })).toBeInTheDocument();
    expect(screen.getByRole("img", { name: "3.0 out of 5 stars" })).toBeInTheDocument();
    expect(loadReviews).toHaveBeenCalledWith(1);
});

test("shows an empty message when there are no reviews", async () => {
    render(<ReviewList courseId={1} loadReviews={jest.fn().mockResolvedValue([])} />);

    expect(await screen.findByText(/No reviews yet/)).toBeInTheDocument();
});

test("shows an error when reviews cannot be loaded", async () => {
    render(<ReviewList courseId={1} loadReviews={jest.fn().mockRejectedValue(new Error("down"))} />);

    expect(await screen.findByRole("alert")).toHaveTextContent("Unable to load reviews.");
});
