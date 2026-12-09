import {
    render,
    screen,
    fireEvent,
} from "@testing-library/react";

import AssessmentCard from
    "../components/molecules/AssessmentCard.jsx";

describe("AssessmentCard", () => {
    const assessment = {
        id: 1,
        courseId: 101,
        title: "Java Fundamentals Quiz",
        description: "Test your Java knowledge.",
        passingPercentage: 70,
        status: "PUBLISHED",
    };

    let onViewDetails;

    beforeEach(() => {
        onViewDetails = jest.fn();
    });

    function renderCard(overrides = {}) {
        return render(
            <AssessmentCard
                assessment={assessment}
                onViewDetails={onViewDetails}
                {...overrides}
            />
        );
    }

    describe("rendering and metadata", () => {
        test("renders the assessment as an article", () => {
            renderCard();

            expect(
                screen.getByRole("article")
            ).toBeInTheDocument();
        });

        test("renders the assessment title as a heading", () => {
            renderCard();

            expect(
                screen.getByRole("heading", {
                    name: assessment.title,
                    level: 3,
                })
            ).toBeInTheDocument();
        });

        test("renders the assessment description", () => {
            renderCard();

            expect(
                screen.getByText(assessment.description)
            ).toBeInTheDocument();
        });

        test("renders the passing score label", () => {
            renderCard();

            expect(
                screen.getByText("Passing score")
            ).toBeInTheDocument();
        });

        test("renders the passing percentage", () => {
            renderCard();

            expect(
                screen.getByText("70%")
            ).toBeInTheDocument();
        });

        test("uses the reusable Card component", () => {
            renderCard();

            expect(
                screen.getByRole("article")
            ).toHaveClass("m4-card");
        });

        test("applies the assessment card class", () => {
            renderCard();

            expect(
                screen.getByRole("article")
            ).toHaveClass("m4-assessment-card");
        });

        test("supports a custom class name", () => {
            renderCard({
                className: "custom-assessment",
            });

            expect(
                screen.getByRole("article")
            ).toHaveClass("custom-assessment");
        });

        test.each([
            null,
            undefined,
            "",
            "   ",
        ])(
            "displays fallback text for missing description %p",
            description => {
                renderCard({
                    assessment: {
                        ...assessment,
                        description,
                    },
                });

                expect(
                    screen.getByText(
                        "No description provided."
                    )
                ).toBeInTheDocument();
            }
        );
    });

    describe("passing percentage", () => {
        test.each([
            [0, "0%"],
            [50, "50%"],
            [75.5, "75.5%"],
            [100, "100%"],
        ])(
            "renders a valid passing percentage of %p",
            (passingPercentage, expected) => {
                renderCard({
                    assessment: {
                        ...assessment,
                        passingPercentage,
                    },
                });

                expect(
                    screen.getByText(expected)
                ).toBeInTheDocument();
            }
        );

        test.each([
            null,
            undefined,
            NaN,
            Infinity,
            -1,
            101,
            "70",
        ])(
            "displays a fallback for invalid percentage %p",
            passingPercentage => {
                renderCard({
                    assessment: {
                        ...assessment,
                        passingPercentage,
                    },
                });

                expect(
                    screen.getByText("—")
                ).toBeInTheDocument();
            }
        );
    });

    describe("assessment lifecycle status", () => {
        test.each([
            ["DRAFT", "Draft"],
            ["PUBLISHED", "Published"],
            ["CLOSED", "Closed"],
            ["INVALID", "Unknown"],
            [undefined, "Unknown"],
        ])(
            "renders the correct badge for status %p",
            (status, expectedLabel) => {
                renderCard({
                    assessment: {
                        ...assessment,
                        status,
                    },
                });

                expect(
                    screen.getByText(expectedLabel)
                ).toHaveClass("m4-status-badge");
            }
        );
    });

    describe("details interaction", () => {
        test("renders an enabled View details button", () => {
            renderCard();

            expect(
                screen.getByRole("button", {
                    name: "View details",
                })
            ).toBeEnabled();
        });

        test("notifies the parent with the assessment ID", () => {
            renderCard();

            fireEvent.click(
                screen.getByRole("button", {
                    name: "View details",
                })
            );

            expect(
                onViewDetails
            ).toHaveBeenCalledTimes(1);

            expect(
                onViewDetails
            ).toHaveBeenCalledWith(assessment.id);
        });

        test.each([
            "DRAFT",
            "PUBLISHED",
            "CLOSED",
        ])(
            "allows viewing details for status %s",
            status => {
                renderCard({
                    assessment: {
                        ...assessment,
                        status,
                    },
                });

                fireEvent.click(
                    screen.getByRole("button", {
                        name: "View details",
                    })
                );

                expect(
                    onViewDetails
                ).toHaveBeenCalledWith(assessment.id);
            }
        );

        test("does not notify the parent during rendering", () => {
            renderCard();

            expect(
                onViewDetails
            ).not.toHaveBeenCalled();
        });

        test("disables the details button while busy", () => {
            renderCard({
                busy: true,
            });

            expect(
                screen.getByRole("button", {
                    name: "View details",
                })
            ).toBeDisabled();
        });

        test("does not notify the parent while busy", () => {
            renderCard({
                busy: true,
            });

            fireEvent.click(
                screen.getByRole("button", {
                    name: "View details",
                })
            );

            expect(
                onViewDetails
            ).not.toHaveBeenCalled();
        });
    });

    describe("selected assessment", () => {
        test("is not selected by default", () => {
            renderCard();

            expect(
                screen.getByRole("article")
            ).not.toHaveClass(
                "m4-assessment-card--selected"
            );
        });

        test("applies selected styling when selected", () => {
            renderCard({
                selected: true,
            });

            expect(
                screen.getByRole("article")
            ).toHaveClass(
                "m4-assessment-card--selected"
            );
        });

        test("indicates the currently selected assessment accessibly", () => {
            renderCard({
                selected: true,
            });

            expect(
                screen.getByRole("button", {
                    name: "View details",
                })
            ).toHaveAttribute(
                "aria-current",
                "true"
            );
        });

        test("does not indicate an unselected assessment as current", () => {
            renderCard({
                selected: false,
            });

            expect(
                screen.getByRole("button", {
                    name: "View details",
                })
            ).not.toHaveAttribute("aria-current");
        });

        test("updates selected styling when the parent changes selection", () => {
            const { rerender } = renderCard({
                selected: true,
            });

            rerender(
                <AssessmentCard
                    assessment={assessment}
                    onViewDetails={onViewDetails}
                    selected={false}
                />
            );

            expect(
                screen.getByRole("article")
            ).not.toHaveClass(
                "m4-assessment-card--selected"
            );

            expect(
                screen.getByRole("button", {
                    name: "View details",
                })
            ).not.toHaveAttribute("aria-current");
        });

        test("allows viewing an already selected assessment", () => {
            renderCard({
                selected: true,
            });

            fireEvent.click(
                screen.getByRole("button", {
                    name: "View details",
                })
            );

            expect(
                onViewDetails
            ).toHaveBeenCalledWith(assessment.id);
        });
    });
});