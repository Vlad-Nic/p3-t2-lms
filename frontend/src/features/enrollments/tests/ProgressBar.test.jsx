import { render, screen } from "@testing-library/react";
import ProgressBar from "../components/atoms/ProgressBar.jsx";

describe("ProgressBar", () => {
    test("renders an accessible progress bar", () => {
        render(
            <ProgressBar
                value={3}
                max={5}
                label="Questions answered"
            />
        );

        const progress = screen.getByRole(
            "progressbar",
            { name: "Questions answered" }
        );

        expect(progress).toHaveAttribute(
            "aria-valuemin",
            "0"
        );

        expect(progress).toHaveAttribute(
            "aria-valuemax",
            "5"
        );

        expect(progress).toHaveAttribute(
            "aria-valuenow",
            "3"
        );
    });

    test("displays the label and progress count", () => {
        render(
            <ProgressBar
                value={3}
                max={5}
                label="Questions answered"
            />
        );

        expect(
            screen.getByText("Questions answered")
        ).toBeInTheDocument();

        expect(
            screen.getByText("3 of 5")
        ).toBeInTheDocument();
    });

    test.each([
        [0, 5, 0, 0],
        [1, 5, 1, 20],
        [3, 5, 3, 60],
        [5, 5, 5, 100],
        [-2, 5, 0, 0],
        [8, 5, 5, 100],
        [2.5, 5, 2.5, 50],
    ])(
        "normalizes value %s with maximum %s",
        (value, max, expectedValue, percentage) => {
            const { container } = render(
                <ProgressBar
                    value={value}
                    max={max}
                    label="Progress"
                />
            );

            expect(
                screen.getByRole("progressbar")
            ).toHaveAttribute(
                "aria-valuenow",
                String(expectedValue)
            );

            expect(
                container.querySelector(
                    ".m4-progress-fill"
                )
            ).toHaveStyle({
                width: `${percentage}%`,
            });

            expect(
                screen.getByText(
                    `${expectedValue} of ${max}`
                )
            ).toBeInTheDocument();
        }
    );

    test.each([
        null,
        undefined,
        NaN,
        Infinity,
        -Infinity,
        "3",
    ])(
        "normalizes invalid value %s to zero",
        value => {
            render(
                <ProgressBar
                    value={value}
                    max={5}
                />
            );

            expect(
                screen.getByRole("progressbar")
            ).toHaveAttribute(
                "aria-valuenow",
                "0"
            );

            expect(
                screen.getByText("0 of 5")
            ).toBeInTheDocument();
        }
    );

    test.each([
        0,
        -5,
        null,
        NaN,
        Infinity,
        -Infinity,
        "5",
    ])(
        "uses a safe fallback for invalid maximum %s",
        max => {
            const { container } = render(
                <ProgressBar
                    value={3}
                    max={max}
                />
            );

            const progress =
                screen.getByRole("progressbar");

            expect(progress).toHaveAttribute(
                "aria-valuemax",
                "1"
            );

            expect(progress).toHaveAttribute(
                "aria-valuenow",
                "0"
            );

            expect(
                container.querySelector(
                    ".m4-progress-fill"
                )
            ).toHaveStyle({
                width: "0%",
            });
        }
    );

    test("uses safe defaults when props are omitted", () => {
        render(<ProgressBar />);

        const progress = screen.getByRole(
            "progressbar",
            { name: "Progress" }
        );

        expect(progress).toHaveAttribute(
            "aria-valuenow",
            "0"
        );

        expect(progress).toHaveAttribute(
            "aria-valuemax",
            "100"
        );

        expect(
            screen.getByText("0 of 100")
        ).toBeInTheDocument();
    });

    test("supports an additional CSS class", () => {
        const { container } = render(
            <ProgressBar
                value={2}
                max={5}
                className="custom-progress"
            />
        );

        expect(
            container.querySelector(".m4-progress")
        ).toHaveClass("custom-progress");
    });

    test("updates when progress changes", () => {
        const { rerender, container } = render(
            <ProgressBar value={1} max={5} />
        );

        rerender(
            <ProgressBar value={4} max={5} />
        );

        expect(
            screen.getByRole("progressbar")
        ).toHaveAttribute(
            "aria-valuenow",
            "4"
        );

        expect(
            screen.getByText("4 of 5")
        ).toBeInTheDocument();

        expect(
            container.querySelector(
                ".m4-progress-fill"
            )
        ).toHaveStyle({
            width: "80%",
        });
    });
});