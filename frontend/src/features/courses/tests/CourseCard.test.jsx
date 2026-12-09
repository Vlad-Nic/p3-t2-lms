import { render, screen } from "@testing-library/react";
import CourseCard from "../components/organisms/CourseCard.jsx";

test("displays the course title and description", () => {
    // Explicit test data, not a live API response or the final shared DTO.
    const course = {
        id: 101,
        title: "Java Basics",
        description: "Learn Java fundamentals.",
    };

    render(<CourseCard course={course} />);

    expect(
        screen.getByRole("heading", {
            level: 2,
            name: "Java Basics",
        }),
    ).toBeInTheDocument();

    expect(
        screen.getByText("Learn Java fundamentals."),
    ).toBeInTheDocument();
});
