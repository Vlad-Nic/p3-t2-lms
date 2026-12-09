import { render, screen, fireEvent } from "@testing-library/react";
import FeedbackMessage from "../components/molecules/FeedbackMessage.jsx";

describe("FeedbackMessage", () => {
    test.each([
        ["success", "status"],
        ["error", "alert"],
        ["warning", "alert"],
        ["info", "status"],
    ])(
        "renders %s feedback with the appropriate role",
        (type, role) => {
            render(
                <FeedbackMessage
                    type={type}
                    message="Feedback message"
                />
            );

            const feedback = screen.getByRole(role);

            expect(feedback).toHaveTextContent(
                "Feedback message"
            );

            expect(feedback).toHaveClass(
                "m4-feedback-message",
                `m4-feedback-message--${type}`
            );
        }
    );

    test("defaults to informational feedback", () => {
        render(
            <FeedbackMessage message="Information" />
        );

        expect(
            screen.getByRole("status")
        ).toHaveClass("m4-feedback-message--info");
    });

    test.each([
        "invalid",
        "",
        null,
    ])(
        "uses informational feedback for unsupported type %s",
        type => {
            render(
                <FeedbackMessage
                    type={type}
                    message="Information"
                />
            );

            expect(
                screen.getByRole("status")
            ).toHaveClass(
                "m4-feedback-message--info"
            );
        }
    );

    test.each([
        undefined,
        null,
        "",
        "   ",
    ])(
        "renders nothing for an empty message %s",
        message => {
            const { container } = render(
                <FeedbackMessage message={message} />
            );

            expect(container).toBeEmptyDOMElement();
        }
    );

    test("renders nothing when the message is omitted", () => {
        const { container } = render(
            <FeedbackMessage />
        );

        expect(container).toBeEmptyDOMElement();
    });

    test("renders a dismiss button when requested", () => {
        render(
            <FeedbackMessage
                message="Assessment published"
                type="success"
                onDismiss={jest.fn()}
            />
        );

        expect(
            screen.getByRole("button", {
                name: "Dismiss message",
            })
        ).toBeInTheDocument();
    });

    test("calls the dismiss handler when clicked", () => {
        const onDismiss = jest.fn();

        render(
            <FeedbackMessage
                message="Assessment published"
                type="success"
                onDismiss={onDismiss}
            />
        );

        fireEvent.click(
            screen.getByRole("button", {
                name: "Dismiss message",
            })
        );

        expect(onDismiss).toHaveBeenCalledTimes(1);
    });

    test("does not render a dismiss button by default", () => {
        render(
            <FeedbackMessage message="Information" />
        );

        expect(
            screen.queryByRole("button")
        ).not.toBeInTheDocument();
    });

    test("ignores an invalid dismiss handler", () => {
        render(
            <FeedbackMessage
                message="Information"
                onDismiss="invalid"
            />
        );

        expect(
            screen.queryByRole("button")
        ).not.toBeInTheDocument();
    });

    test("supports an additional CSS class", () => {
        render(
            <FeedbackMessage
                message="Information"
                className="custom-feedback"
            />
        );

        expect(
            screen.getByRole("status")
        ).toHaveClass(
            "m4-feedback-message",
            "custom-feedback"
        );
    });

    test("updates when the feedback changes", () => {
        const { rerender } = render(
            <FeedbackMessage
                message="Assessment published"
                type="success"
            />
        );

        rerender(
            <FeedbackMessage
                message="Unable to publish assessment"
                type="error"
            />
        );

        expect(
            screen.queryByRole("status")
        ).not.toBeInTheDocument();

        expect(
            screen.getByRole("alert")
        ).toHaveTextContent(
            "Unable to publish assessment"
        );
    });

    test("disappears when the message is cleared", () => {
        const { rerender, container } = render(
            <FeedbackMessage message="Information" />
        );

        rerender(
            <FeedbackMessage message="" />
        );

        expect(container).toBeEmptyDOMElement();
    });
});