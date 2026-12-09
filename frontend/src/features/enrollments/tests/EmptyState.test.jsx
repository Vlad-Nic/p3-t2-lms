import { render, screen, fireEvent } from "@testing-library/react";
import EmptyState from "../components/molecules/EmptyState.jsx";

describe("EmptyState", () => {
    test("renders a default heading", () => {
        render(<EmptyState />);

        expect(
            screen.getByRole("heading", {
                level: 2,
                name: "Nothing to display",
            })
        ).toBeInTheDocument();
    });

    test("renders a custom heading", () => {
        render(
            <EmptyState
                title="No assessments available"
            />
        );

        expect(
            screen.getByRole("heading", {
                level: 2,
                name: "No assessments available",
            })
        ).toBeInTheDocument();
    });

    test.each([
        undefined,
        null,
        "",
        "   ",
    ])(
        "uses a default heading for invalid title %s",
        title => {
            render(
                <EmptyState title={title} />
            );

            expect(
                screen.getByRole("heading", {
                    name: "Nothing to display",
                })
            ).toBeInTheDocument();
        }
    );

    test("reuses the Card atom", () => {
        const { container } = render(
            <EmptyState title="No courses" />
        );

        expect(
            container.firstElementChild
        ).toHaveClass(
            "m4-card",
            "m4-empty-state"
        );
    });

    test("applies the empty state heading class", () => {
        render(
            <EmptyState title="No courses" />
        );

        expect(
            screen.getByRole("heading")
        ).toHaveClass("m4-empty-state-title");
    });

    test("renders an optional description", () => {
        render(
            <EmptyState
                title="No assessments available"
                description="Published assessments will appear here."
            />
        );

        expect(
            screen.getByText(
                "Published assessments will appear here."
            )
        ).toHaveClass(
            "m4-empty-state-description"
        );
    });

    test.each([
        undefined,
        null,
        "",
        "   ",
    ])(
        "omits an empty description %s",
        description => {
            const { container } = render(
                <EmptyState
                    title="No courses"
                    description={description}
                />
            );

            expect(
                container.querySelector(
                    ".m4-empty-state-description"
                )
            ).not.toBeInTheDocument();
        }
    );

    test("renders an optional action", () => {
        render(
            <EmptyState
                title="No enrolled courses"
                actions={
                    <button>Browse courses</button>
                }
            />
        );

        expect(
            screen.getByRole("button", {
                name: "Browse courses",
            })
        ).toBeInTheDocument();
    });

    test("preserves action event handlers", () => {
        const onBrowse = jest.fn();

        render(
            <EmptyState
                title="No enrolled courses"
                actions={
                    <button onClick={onBrowse}>
                        Browse courses
                    </button>
                }
            />
        );

        fireEvent.click(
            screen.getByRole("button", {
                name: "Browse courses",
            })
        );

        expect(onBrowse).toHaveBeenCalledTimes(1);
    });

    test("supports multiple actions", () => {
        render(
            <EmptyState
                title="No assessments available"
                actions={
                    <>
                        <button>Refresh</button>
                        <button>Go back</button>
                    </>
                }
            />
        );

        expect(
            screen.getAllByRole("button")
        ).toHaveLength(2);
    });

    test("omits the action container when no actions are provided", () => {
        const { container } = render(
            <EmptyState title="No courses" />
        );

        expect(
            container.querySelector(
                ".m4-empty-state-actions"
            )
        ).not.toBeInTheDocument();
    });

    test("supports an additional CSS class", () => {
        const { container } = render(
            <EmptyState
                title="No courses"
                className="custom-empty-state"
            />
        );

        expect(
            container.firstElementChild
        ).toHaveClass(
            "m4-card",
            "m4-empty-state",
            "custom-empty-state"
        );
    });

    test("updates when its content changes", () => {
        const { rerender } = render(
            <EmptyState
                title="No courses"
                description="Enroll in a course first."
            />
        );

        rerender(
            <EmptyState
                title="No assessments"
                description="Check again later."
            />
        );

        expect(
            screen.queryByRole("heading", {
                name: "No courses",
            })
        ).not.toBeInTheDocument();

        expect(
            screen.getByRole("heading", {
                name: "No assessments",
            })
        ).toBeInTheDocument();

        expect(
            screen.getByText("Check again later.")
        ).toBeInTheDocument();
    });
});