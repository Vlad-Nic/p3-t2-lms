import { render, screen } from "@testing-library/react";
import CourseList from "../components/organisms/CourseList.jsx";

test("displays a card for each course", () => {
    const courses = [
        {
            id: 101,
            title: "Java Basics",
            description: "Learn Java fundamentals.",
        },
        {
            id: 102,
            title: "React Basics",
            description: "Learn React components.",
        },
    ];

    render(<CourseList courses={courses} />);

    expect(screen.getAllByRole("article")).toHaveLength(2);

    for (const course of courses) {
        expect(
            screen.getByRole("heading", {
                level: 2,
                name: course.title,
            }),
        ).toBeInTheDocument();

        expect(
            screen.getByText(course.description),
        ).toBeInTheDocument();
    }
});

test("shows a clear message when there are no courses", () => {
    render(<CourseList courses={[]} />);

    expect(screen.getByText("No courses available.")).toBeInTheDocument();
    expect(screen.queryAllByRole("article")).toHaveLength(0);
});
