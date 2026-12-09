import { render, screen, fireEvent } from "@testing-library/react";
import PageHeader from "../components/molecules/PageHeader.jsx";

describe("PageHeader", () => {
    test("renders the page title as a level-one heading", () => {
        render(
            <PageHeader title="My learning" />
        );

        expect(
            screen.getByRole("heading", {
                level: 1,
                name: "My learning",
            })
        ).toBeInTheDocument();
    });

    test("applies the existing page header classes", () => {
        const { container } = render(
            <PageHeader title="My learning" />
        );

        expect(
            container.firstElementChild
        ).toHaveClass("m4-page-header");

        expect(
            screen.getByRole("heading")
        ).toHaveClass("m4-page-title");
    });

    test("renders an optional description", () => {
        render(
            <PageHeader
                title="My learning"
                description="Manage your enrolled courses."
            />
        );

        expect(
            screen.getByText(
                "Manage your enrolled courses."
            )
        ).toHaveClass("m4-page-description");
    });

    test.each([
        undefined,
        null,
        "",
    ])(
        "omits the description when its value is %s",
        description => {
            const { container } = render(
                <PageHeader
                    title="My learning"
                    description={description}
                />
            );

            expect(
                container.querySelector(
                    ".m4-page-description"
                )
            ).not.toBeInTheDocument();
        }
    );

    test("renders an optional action", () => {
        render(
            <PageHeader
                title="Manage assessments"
                actions={
                    <button>Create assessment</button>
                }
            />
        );

        expect(
            screen.getByRole("button", {
                name: "Create assessment",
            })
        ).toBeInTheDocument();
    });

    test("preserves action event handlers", () => {
        const onCreate = jest.fn();

        render(
            <PageHeader
                title="Manage assessments"
                actions={
                    <button onClick={onCreate}>
                        Create assessment
                    </button>
                }
            />
        );

        fireEvent.click(
            screen.getByRole("button", {
                name: "Create assessment",
            })
        );

        expect(onCreate).toHaveBeenCalledTimes(1);
    });

    test("supports multiple actions", () => {
        render(
            <PageHeader
                title="Manage assessments"
                actions={
                    <>
                        <button>Create</button>
                        <button>Refresh</button>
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
            <PageHeader title="My learning" />
        );

        expect(
            container.querySelector(
                ".m4-page-header-actions"
            )
        ).not.toBeInTheDocument();
    });

    test("supports an additional CSS class", () => {
        const { container } = render(
            <PageHeader
                title="My learning"
                className="custom-header"
            />
        );

        expect(
            container.firstElementChild
        ).toHaveClass(
            "m4-page-header",
            "custom-header"
        );
    });

    test("updates when its content changes", () => {
        const { rerender } = render(
            <PageHeader
                title="My learning"
                description="Your courses"
            />
        );

        rerender(
            <PageHeader
                title="Assessments"
                description="Your available assessments"
            />
        );

        expect(
            screen.getByRole("heading", {
                name: "Assessments",
            })
        ).toBeInTheDocument();

        expect(
            screen.getByText(
                "Your available assessments"
            )
        ).toBeInTheDocument();

        expect(
            screen.queryByText("Your courses")
        ).not.toBeInTheDocument();
    });
});