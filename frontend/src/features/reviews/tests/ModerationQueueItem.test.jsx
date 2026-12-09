import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router-dom";
import ModerationQueueItem from "../components/molecules/ModerationQueueItem.jsx";

const review = { id: 3, courseId: 1, learnerId: 7, rating: 4, content: "Great pacing", createdAt: "2026-12-01T10:00:00Z" };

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

test("shows the review details and a link to the course reviews", () => {
    renderItem();
    expect(screen.getByText("Great pacing")).toBeInTheDocument();
    expect(screen.getByRole("img", { name: "4.0 out of 5 stars" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Course 1" })).toHaveAttribute("href", "/courses/1/reviews");
    expect(screen.getByText(/Learner 7/)).toBeInTheDocument();
});

test("publish and hide call onModerate with the matching status", async () => {
    const onModerate = renderItem();
    await userEvent.click(screen.getByRole("button", { name: "Publish" }));
    await userEvent.click(screen.getByRole("button", { name: "Hide" }));
    expect(onModerate).toHaveBeenNthCalledWith(1, review, "PUBLISHED");
    expect(onModerate).toHaveBeenNthCalledWith(2, review, "HIDDEN");
});

test("buttons are disabled while busy and a missing comment is labelled", () => {
    renderItem({ busy: true, review: { ...review, content: null } });
    expect(screen.getByRole("button", { name: "Publish" })).toBeDisabled();
    expect(screen.getByRole("button", { name: "Hide" })).toBeDisabled();
    expect(screen.getByText("No written review")).toBeInTheDocument();
});

test("shows the course title and learner name when the API sends them", () => {
    renderItem({ review: { ...review, courseTitle: "Java Basics", learnerName: "Liam Lopez" } });
    expect(screen.getByRole("link", { name: "Java Basics" })).toHaveAttribute("href", "/courses/1/reviews");
    expect(screen.getByText(/Liam Lopez/)).toBeInTheDocument();
    expect(screen.queryByText(/Learner 7/)).not.toBeInTheDocument();
});
