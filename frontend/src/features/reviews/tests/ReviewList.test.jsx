import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import ReviewList from "../components/organisms/ReviewList.jsx";

const courseId = "6f0b6a8e-1c2d-4e5f-8a9b-0c1d2e3f4a5b";

function page(content, { number = 0, totalPages = 1 } = {}) {
    return { content, page: number, size: 10, totalElements: content.length, totalPages };
}

const reviews = [
    { id: "r2", rating: 5, comment: "Loved it", createdAt: "2026-12-02T10:00:00Z" },
    { id: "r1", rating: 3, comment: null, createdAt: "2026-12-01T10:00:00Z" },
];

test("shows loading while the reviews request is pending", () => {
    render(<ReviewList courseId={courseId} loadReviews={() => new Promise(() => {})} />);
    expect(screen.getByRole("status")).toHaveTextContent("Loading reviews...");
});

test("lists each review on the first page with its stars and comment", async () => {
    const loadReviews = jest.fn().mockResolvedValue(page(reviews));
    render(<ReviewList courseId={courseId} loadReviews={loadReviews} />);

    const list = await screen.findByRole("list", { name: "Course reviews" });
    expect(list.querySelectorAll("li")).toHaveLength(2);
    expect(screen.getByText("Loved it")).toBeInTheDocument();
    expect(screen.getByRole("img", { name: "5.0 out of 5 stars" })).toBeInTheDocument();
    expect(screen.getByRole("img", { name: "3.0 out of 5 stars" })).toBeInTheDocument();
    expect(loadReviews).toHaveBeenCalledWith(courseId, { page: 0 });
    expect(screen.queryByRole("button", { name: "Show more reviews" })).not.toBeInTheDocument();
});

test("loads the next page when the learner asks for more", async () => {
    const user = userEvent.setup();
    const loadReviews = jest.fn()
        .mockResolvedValueOnce(page([reviews[0]], { totalPages: 2 }))
        .mockResolvedValueOnce(page([reviews[1], reviews[0]], { number: 1, totalPages: 2 }));
    render(<ReviewList courseId={courseId} loadReviews={loadReviews} />);

    await user.click(await screen.findByRole("button", { name: "Show more reviews" }));

    expect(await screen.findByRole("img", { name: "3.0 out of 5 stars" })).toBeInTheDocument();
    expect(screen.getByRole("list", { name: "Course reviews" }).querySelectorAll("li")).toHaveLength(2);
    expect(loadReviews).toHaveBeenLastCalledWith(courseId, { page: 1 });
    expect(screen.queryByRole("button", { name: "Show more reviews" })).not.toBeInTheDocument();
});

test("keeps the loaded reviews and offers a retry when the next page fails", async () => {
    const user = userEvent.setup();
    const loadReviews = jest.fn()
        .mockResolvedValueOnce(page([reviews[0]], { totalPages: 2 }))
        .mockRejectedValueOnce(new Error("down"));
    render(<ReviewList courseId={courseId} loadReviews={loadReviews} />);

    await user.click(await screen.findByRole("button", { name: "Show more reviews" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("Unable to load more reviews");
    expect(screen.getByText("Loved it")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Show more reviews" })).toBeEnabled();
});

test("shows an empty message when there are no reviews", async () => {
    render(<ReviewList courseId={courseId} loadReviews={jest.fn().mockResolvedValue(page([], { totalPages: 0 }))} />);

    expect(await screen.findByText(/No reviews yet/)).toBeInTheDocument();
});

test("shows an error when reviews cannot be loaded", async () => {
    render(<ReviewList courseId={courseId} loadReviews={jest.fn().mockRejectedValue(new Error("down"))} />);

    expect(await screen.findByRole("alert")).toHaveTextContent("Unable to load reviews.");
});
