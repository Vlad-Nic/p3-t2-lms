import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router-dom";
import ModerationQueueItem from "../components/molecules/ModerationQueueItem.jsx";

const review = {
    id: "3a1f0c2e-0000-4000-8000-000000000003",
    courseId: "c0ffee00-1111-4222-8333-444455556666",
    learnerId: "7e57e570-aaaa-4bbb-8ccc-dddddddddddd",
    rating: 4,
    comment: "Great pacing",
    moderationStatus: "VISIBLE",
    createdAt: "2026-12-01T10:00:00Z",
};

function renderItem(props = {}) {
    const onModerate = jest.fn();
    render(
        <MemoryRouter>
            <ul>
                <ModerationQueueItem review={review} onModerate={onModerate} {...props} />
            </ul>
        </MemoryRouter>,
    );
    return onModerate;
}

test("shows the review, its status and a link to the course reviews", () => {
    renderItem({ courseTitle: "Java Basics" });
    expect(screen.getByText("Great pacing")).toBeInTheDocument();
    expect(screen.getByText("Visible")).toBeInTheDocument();
    expect(screen.getByRole("img", { name: "4.0 out of 5 stars" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Java Basics" }))
        .toHaveAttribute("href", `/courses/${review.courseId}/reviews`);
    expect(screen.getByText(/Learner 7e57e570/)).toBeInTheDocument();
});

test("falls back to a short course id before the title loads", () => {
    renderItem();
    expect(screen.getByRole("link", { name: "Course c0ffee00" })).toBeInTheDocument();
});

test("a visible review can be hidden", async () => {
    const onModerate = renderItem();
    await userEvent.click(screen.getByRole("button", { name: "Hide" }));
    expect(onModerate).toHaveBeenCalledWith(review, "HIDDEN");
    expect(screen.queryByRole("button", { name: "Show again" })).not.toBeInTheDocument();
});

test("a hidden review can be shown again", async () => {
    const hidden = { ...review, moderationStatus: "HIDDEN" };
    const onModerate = renderItem({ review: hidden });
    expect(screen.getByText("Hidden")).toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: "Show again" }));
    expect(onModerate).toHaveBeenCalledWith(hidden, "VISIBLE");
});

test("the action is disabled while busy and a missing comment is labelled", () => {
    renderItem({ busy: true, review: { ...review, comment: null } });
    expect(screen.getByRole("button", { name: "Hide" })).toBeDisabled();
    expect(screen.getByText("No written review")).toBeInTheDocument();
});
