import { render, screen } from "@testing-library/react";
import LoadingState from "../components/molecules/LoadingState.jsx";

describe("LoadingState", () => {
    test("renders an accessible loading status", () => {
        render(<LoadingState />);

        const loading = screen.getByRole("status");

        expect(loading).toBeInTheDocument();

        expect(loading).toHaveAttribute(
            "aria-busy",
            "true"
        );
    });

    test("renders the default loading message", () => {
        render(<LoadingState />);

        expect(
            screen.getByText("Loading...")
        ).toBeInTheDocument();
    });

    test("renders a custom loading message", () => {
        render(
            <LoadingState
                message="Loading assessments..."
            />
        );

        expect(
            screen.getByRole("status")
        ).toHaveTextContent(
            "Loading assessments..."
        );
    });

    test.each([
        undefined,
        null,
        "",
        "   ",
    ])(
        "uses the default message for invalid message %s",
        message => {
            render(
                <LoadingState message={message} />
            );

            expect(
                screen.getByText("Loading...")
            ).toBeInTheDocument();
        }
    );

    test("applies the loading state classes", () => {
        render(<LoadingState />);

        expect(
            screen.getByRole("status")
        ).toHaveClass("m4-loading-state");

        expect(
            screen.getByText("Loading...")
        ).toHaveClass("m4-loading-message");
    });

    test("renders a decorative loading spinner", () => {
        const { container } = render(
            <LoadingState />
        );

        const spinner = container.querySelector(
            ".m4-loading-spinner"
        );

        expect(spinner).toBeInTheDocument();

        expect(spinner).toHaveAttribute(
            "aria-hidden",
            "true"
        );
    });

    test("supports an additional CSS class", () => {
        render(
            <LoadingState
                className="custom-loading"
            />
        );

        expect(
            screen.getByRole("status")
        ).toHaveClass(
            "m4-loading-state",
            "custom-loading"
        );
    });

    test("updates when the loading message changes", () => {
        const { rerender } = render(
            <LoadingState
                message="Loading courses..."
            />
        );

        rerender(
            <LoadingState
                message="Loading assessments..."
            />
        );

        expect(
            screen.queryByText("Loading courses...")
        ).not.toBeInTheDocument();

        expect(
            screen.getByText("Loading assessments...")
        ).toBeInTheDocument();
    });
});