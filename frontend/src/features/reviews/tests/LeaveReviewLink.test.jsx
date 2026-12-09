import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import EnrollmentCard from "../../enrollments/components/organisms/EnrollmentCard.jsx";

const course = { id: 101, title: "Java Fundamentals", description: "Basics.", category: "Java" };

function renderCard(status, onLeaveReview) {
    render(
        <EnrollmentCard
            course={course}
            enrollment={{ id: 25, courseId: 101, status, enrolledAt: "2026-12-01T10:00:00Z" }}
            busy={false}
            onEnroll={jest.fn()}
            onCancel={jest.fn()}
            onViewAssessments={jest.fn()}
            onLeaveReview={onLeaveReview}
        />,
    );
}

test("a completed enrollment offers Leave a review and passes the course id", async () => {
    const onLeaveReview = jest.fn();
    renderCard("COMPLETED", onLeaveReview);

    await userEvent.click(screen.getByRole("button", { name: "Leave a review" }));

    expect(onLeaveReview).toHaveBeenCalledWith(101);
});

test("an active enrollment does not offer a review yet", () => {
    renderCard("ACTIVE", jest.fn());
    expect(screen.queryByRole("button", { name: "Leave a review" })).not.toBeInTheDocument();
});

test("the button stays hidden when no review handler is passed", () => {
    renderCard("COMPLETED", undefined);
    expect(screen.queryByRole("button", { name: "Leave a review" })).not.toBeInTheDocument();
});
