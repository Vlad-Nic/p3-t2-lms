import { render, screen } from "@testing-library/react";
import SummaryMetric from "../components/molecules/SummaryMetric.jsx";

describe("SummaryMetric", () => {
    test("renders the metric label and value", () => {
        render(
            <SummaryMetric
                label="Enrolled courses"
                value={3}
            />
        );

        expect(
            screen.getByText("Enrolled courses")
        ).toBeInTheDocument();

        expect(
            screen.getByText("3")
        ).toBeInTheDocument();
    });

    test("reuses the Card atom and metric styling", () => {
        const { container } = render(
            <SummaryMetric
                label="Enrolled courses"
                value={3}
            />
        );

        expect(
            container.firstElementChild
        ).toHaveClass(
            "m4-card",
            "m4-summary-metric"
        );

        expect(
            screen.getByText("Enrolled courses")
        ).toHaveClass(
            "m4-summary-metric-label"
        );

        expect(
            screen.getByText("3")
        ).toHaveClass(
            "m4-summary-metric-value"
        );
    });

    test.each([
        [0, "0"],
        [1, "1"],
        [25, "25"],
        [2.5, "2.5"],
        ["80%", "80%"],
        ["3 of 5", "3 of 5"],
        ["Passed", "Passed"],
    ])(
        "renders value %s correctly",
        (value, expected) => {
            render(
                <SummaryMetric
                    label="Metric"
                    value={value}
                />
            );

            expect(
                screen.getByText(expected)
            ).toBeInTheDocument();
        }
    );

    test.each([
        null,
        undefined,
        "",
        NaN,
        Infinity,
        -Infinity,
    ])(
        "renders a fallback for missing or invalid value %s",
        value => {
            render(
                <SummaryMetric
                    label="Latest score"
                    value={value}
                />
            );

            expect(
                screen.getByText("—")
            ).toBeInTheDocument();
        }
    );

    test("renders a fallback when value is omitted", () => {
        render(
            <SummaryMetric label="Latest score" />
        );

        expect(
            screen.getByText("—")
        ).toBeInTheDocument();
    });

    test("renders an optional description", () => {
        render(
            <SummaryMetric
                label="Assessments passed"
                value={2}
                description="Across all enrolled courses"
            />
        );

        expect(
            screen.getByText(
                "Across all enrolled courses"
            )
        ).toHaveClass(
            "m4-summary-metric-description"
        );
    });

    test.each([
        undefined,
        null,
        "",
    ])(
        "omits the description when its value is %s",
        description => {
            const { container } = render(
                <SummaryMetric
                    label="Attempts"
                    value={2}
                    description={description}
                />
            );

            expect(
                container.querySelector(
                    ".m4-summary-metric-description"
                )
            ).not.toBeInTheDocument();
        }
    );

    test("supports an additional CSS class", () => {
        const { container } = render(
            <SummaryMetric
                label="Latest score"
                value="80%"
                className="custom-metric"
            />
        );

        expect(
            container.firstElementChild
        ).toHaveClass(
            "m4-card",
            "m4-summary-metric",
            "custom-metric"
        );
    });

    test("updates when its value changes", () => {
        const { rerender } = render(
            <SummaryMetric
                label="Attempts"
                value={1}
            />
        );

        rerender(
            <SummaryMetric
                label="Attempts"
                value={2}
            />
        );

        expect(
            screen.getByText("2")
        ).toBeInTheDocument();

        expect(
            screen.queryByText("1")
        ).not.toBeInTheDocument();
    });

    test("renders multiple independent metrics", () => {
        render(
            <>
                <SummaryMetric
                    label="Enrolled courses"
                    value={3}
                />

                <SummaryMetric
                    label="Assessments passed"
                    value={2}
                />
            </>
        );

        expect(
            screen.getByText("Enrolled courses")
        ).toBeInTheDocument();

        expect(
            screen.getByText("Assessments passed")
        ).toBeInTheDocument();

        expect(
            screen.getByText("3")
        ).toBeInTheDocument();

        expect(
            screen.getByText("2")
        ).toBeInTheDocument();
    });
});