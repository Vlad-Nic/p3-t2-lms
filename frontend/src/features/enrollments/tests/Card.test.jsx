import { render, screen } from "@testing-library/react";
import Card from "../components/atoms/Card.jsx";

describe("Card", () => {
    test("renders its children", () => {
        render(
            <Card>
                <h2>Java Fundamentals</h2>
                <p>Continue your learning journey.</p>
            </Card>
        );

        expect(
            screen.getByRole("heading", {
                name: "Java Fundamentals",
            })
        ).toBeInTheDocument();

        expect(
            screen.getByText(
                "Continue your learning journey."
            )
        ).toBeInTheDocument();
    });

    test("applies the default card class", () => {
        const { container } = render(
            <Card>Card content</Card>
        );

        expect(
            container.firstElementChild
        ).toHaveClass("m4-card");
    });

    test("preserves the base class with a custom class", () => {
        const { container } = render(
            <Card className="custom-card">
                Card content
            </Card>
        );

        expect(
            container.firstElementChild
        ).toHaveClass(
            "m4-card",
            "custom-card"
        );
    });

    test("renders a div by default", () => {
        const { container } = render(
            <Card>Card content</Card>
        );

        expect(
            container.firstElementChild.tagName
        ).toBe("DIV");
    });

    test("supports a semantic article element", () => {
        render(
            <Card
                as="article"
                aria-label="Enrollment details"
            >
                Course information
            </Card>
        );

        expect(
            screen.getByRole("article", {
                name: "Enrollment details",
            })
        ).toHaveClass("m4-card");
    });

    test("supports a semantic section element", () => {
        render(
            <Card
                as="section"
                aria-label="Assessment summary"
            >
                Assessment information
            </Card>
        );

        expect(
            screen.getByRole("region", {
                name: "Assessment summary",
            })
        ).toHaveClass("m4-card");
    });

    test("forwards additional HTML attributes", () => {
        render(
            <Card
                id="assessment-card"
                data-testid="assessment-card"
                title="Assessment details"
            >
                Card content
            </Card>
        );

        const card = screen.getByTestId(
            "assessment-card"
        );

        expect(card).toHaveAttribute(
            "id",
            "assessment-card"
        );

        expect(card).toHaveAttribute(
            "title",
            "Assessment details"
        );
    });

    test("supports an empty card", () => {
        const { container } = render(<Card />);

        expect(
            container.firstElementChild
        ).toBeEmptyDOMElement();
    });
});