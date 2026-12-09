import { render, screen } from "@testing-library/react";
import StatusBadge from "../components/atoms/StatusBadge.jsx";

describe("StatusBadge", () => {
    test.each([
        ["ACTIVE", "Enrolled", "success"],
        ["CANCELLED", "Cancelled", "neutral"],
        ["COMPLETED", "Completed", "success"],
        ["DRAFT", "Draft", "neutral"],
        ["PUBLISHED", "Published", "primary"],
        ["CLOSED", "Closed", "neutral"],
        ["PASSED", "Passed", "success"],
        ["FAILED", "Not passed", "danger"],
    ])(
        "renders %s with the correct label and variant",
        (status, label, variant) => {
            render(<StatusBadge status={status} />);

            const badge = screen.getByText(label);

            expect(badge).toBeInTheDocument();
            expect(badge).toHaveClass("m4-status-badge");
            expect(badge).toHaveClass(
                `m4-status-badge--${variant}`
            );
        }
    );

    test.each([
        "INVALID",
        "",
        null,
        undefined,
    ])(
        "renders a neutral fallback for invalid status %s",
        status => {
            render(<StatusBadge status={status} />);

            const badge = screen.getByText("Unknown");

            expect(badge).toHaveClass(
                "m4-status-badge--neutral"
            );
        }
    );

    test("renders the default badge when status is omitted", () => {
        render(<StatusBadge />);

        expect(
            screen.getByText("Unknown")
        ).toBeInTheDocument();
    });

    test("supports an additional CSS class", () => {
        render(
            <StatusBadge
                status="PUBLISHED"
                className="custom-badge"
            />
        );

        expect(
            screen.getByText("Published")
        ).toHaveClass(
            "m4-status-badge",
            "m4-status-badge--primary",
            "custom-badge"
        );
    });

    test("updates when the status changes", () => {
        const { rerender } = render(
            <StatusBadge status="DRAFT" />
        );

        expect(
            screen.getByText("Draft")
        ).toBeInTheDocument();

        rerender(
            <StatusBadge status="PUBLISHED" />
        );

        expect(
            screen.queryByText("Draft")
        ).not.toBeInTheDocument();

        expect(
            screen.getByText("Published")
        ).toHaveClass("m4-status-badge--primary");
    });
});