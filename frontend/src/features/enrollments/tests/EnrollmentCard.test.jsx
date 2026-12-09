import { render, screen, fireEvent } from "@testing-library/react";
import EnrollmentCard from "../components/organisms/EnrollmentCard.jsx";

describe("EnrollmentCard", () => {
    const course = {
        id: 101,
        title: "Java Fundamentals",
        category: "DEVELOPMENT",
        description: "Build a strong foundation in Java programming.",
    };

    const enrollment = {
        id: 25,
        courseId: 101,
        learnerId: 10,
        status: "ACTIVE",
        enrolledAt: "2026-12-01T12:00:00.000Z",
    };

    let onEnroll;
    let onCancel;
    let onViewAssessments;

    beforeEach(() => {
        onEnroll = jest.fn();
        onCancel = jest.fn();
        onViewAssessments = jest.fn();
    });

    function renderCard(overrides = {}) {
        return render(
            <EnrollmentCard
                course={course}
                enrollment={null}
                busy={false}
                onEnroll={onEnroll}
                onCancel={onCancel}
                onViewAssessments={onViewAssessments}
                {...overrides}
            />
        );
    }

    describe("course rendering", () => {
        test("renders the course title as a heading", () => {
            renderCard();

            expect(
                screen.getByRole("heading", {
                    level: 2,
                    name: course.title,
                })
            ).toBeInTheDocument();
        });

        test("renders the course category", () => {
            renderCard();

            expect(
                screen.getByText(course.category)
            ).toBeInTheDocument();
        });

        test("renders the course description", () => {
            renderCard();

            expect(
                screen.getByText(course.description)
            ).toBeInTheDocument();
        });

        test("renders a semantic article with card styling", () => {
            renderCard();

            expect(
                screen.getByRole("article")
            ).toHaveClass(
                "m4-card",
                "m4-enrollment-card"
            );
        });

        test("marks the decorative banner as hidden from assistive technology", () => {
            const { container } = renderCard();

            expect(
                container.querySelector(".m4-course-banner")
            ).toHaveAttribute("aria-hidden", "true");
        });

        test("renders updated course information", () => {
            const props = {
                course,
                enrollment: null,
                busy: false,
                onEnroll,
                onCancel,
                onViewAssessments,
            };

            const { rerender } = render(
                <EnrollmentCard {...props} />
            );

            rerender(
                <EnrollmentCard
                    {...props}
                    course={{
                        id: 102,
                        title: "Foundations of SQL",
                        category: "DATA",
                        description: "Learn relational databases.",
                    }}
                />
            );

            expect(
                screen.getByRole("heading", {
                    name: "Foundations of SQL",
                })
            ).toBeInTheDocument();

            expect(
                screen.queryByText(course.title)
            ).not.toBeInTheDocument();
        });
    });

    describe("enrollment status", () => {
        test("renders the enroll action for an unenrolled course", () => {
            renderCard();

            expect(
                screen.getByRole("button", {
                    name: "Enroll now",
                })
            ).toBeEnabled();

            expect(
                screen.queryByRole("button", {
                    name: "View assessments",
                })
            ).not.toBeInTheDocument();

            expect(
                screen.queryByRole("button", {
                    name: "Unenroll",
                })
            ).not.toBeInTheDocument();
        });

        test("does not display a status badge without an enrollment", () => {
            const { container } = renderCard();

            expect(
                container.querySelector(".m4-status-badge")
            ).not.toBeInTheDocument();
        });

        test.each([
            ["ACTIVE", "Enrolled"],
            ["COMPLETED", "Completed"],
        ])(
            "renders the correct badge for %s enrollment",
            (status, label) => {
                renderCard({
                    enrollment: {
                        ...enrollment,
                        status,
                    },
                });

                expect(
                    screen.getByText(label)
                ).toHaveClass(
                    "m4-status-badge",
                    "m4-status-badge--success"
                );
            }
        );

        test.each([
            "ACTIVE",
            "COMPLETED",
        ])(
            "renders enrolled-course actions for %s status",
            status => {
                renderCard({
                    enrollment: {
                        ...enrollment,
                        status,
                    },
                });

                expect(
                    screen.getByRole("button", {
                        name: "View assessments",
                    })
                ).toBeEnabled();

                expect(
                    screen.getByRole("button", {
                        name: "Unenroll",
                    })
                ).toBeEnabled();

                expect(
                    screen.queryByRole("button", {
                        name: "Enroll now",
                    })
                ).not.toBeInTheDocument();
            }
        );

        test("renders a cancelled enrollment badge", () => {
            renderCard({
                enrollment: {
                    ...enrollment,
                    status: "CANCELLED",
                },
            });

            expect(
                screen.getByText("Cancelled")
            ).toHaveClass(
                "m4-status-badge",
                "m4-status-badge--neutral"
            );
        });

        test("allows a cancelled learner to enroll again", () => {
            renderCard({
                enrollment: {
                    ...enrollment,
                    status: "CANCELLED",
                },
            });

            expect(
                screen.getByRole("button", {
                    name: "Enroll again",
                })
            ).toBeEnabled();

            expect(
                screen.queryByRole("button", {
                    name: "View assessments",
                })
            ).not.toBeInTheDocument();

            expect(
                screen.queryByRole("button", {
                    name: "Unenroll",
                })
            ).not.toBeInTheDocument();
        });

        test.each([
            "INVALID",
            "",
            null,
            undefined,
        ])(
            "renders an unknown badge without actions for status %s",
            status => {
                renderCard({
                    enrollment: {
                        ...enrollment,
                        status,
                    },
                });

                expect(
                    screen.getByText("Unknown")
                ).toHaveClass(
                    "m4-status-badge",
                    "m4-status-badge--neutral"
                );

                expect(
                    screen.queryByRole("button")
                ).not.toBeInTheDocument();
            }
        );
    });

    describe("action callbacks", () => {
        test("passes the course ID to the enrollment callback", () => {
            renderCard();

            fireEvent.click(
                screen.getByRole("button", {
                    name: "Enroll now",
                })
            );

            expect(onEnroll).toHaveBeenCalledTimes(1);
            expect(onEnroll).toHaveBeenCalledWith(course.id);

            expect(onCancel).not.toHaveBeenCalled();
            expect(onViewAssessments).not.toHaveBeenCalled();
        });

        test("passes the course ID when enrolling again", () => {
            renderCard({
                enrollment: {
                    ...enrollment,
                    status: "CANCELLED",
                },
            });

            fireEvent.click(
                screen.getByRole("button", {
                    name: "Enroll again",
                })
            );

            expect(onEnroll).toHaveBeenCalledTimes(1);
            expect(onEnroll).toHaveBeenCalledWith(course.id);
        });

        test.each([
            "ACTIVE",
            "COMPLETED",
        ])(
            "passes the enrollment ID when cancelling %s enrollment",
            status => {
                renderCard({
                    enrollment: {
                        ...enrollment,
                        status,
                    },
                });

                fireEvent.click(
                    screen.getByRole("button", {
                        name: "Unenroll",
                    })
                );

                expect(onCancel).toHaveBeenCalledTimes(1);
                expect(onCancel).toHaveBeenCalledWith(
                    enrollment.id
                );

                expect(onEnroll).not.toHaveBeenCalled();
                expect(onViewAssessments).not.toHaveBeenCalled();
            }
        );

        test.each([
            "ACTIVE",
            "COMPLETED",
        ])(
            "passes the course ID when viewing assessments for %s enrollment",
            status => {
                renderCard({
                    enrollment: {
                        ...enrollment,
                        status,
                    },
                });

                fireEvent.click(
                    screen.getByRole("button", {
                        name: "View assessments",
                    })
                );

                expect(
                    onViewAssessments
                ).toHaveBeenCalledTimes(1);

                expect(
                    onViewAssessments
                ).toHaveBeenCalledWith(course.id);

                expect(onEnroll).not.toHaveBeenCalled();
                expect(onCancel).not.toHaveBeenCalled();
            }
        );
    });

    describe("busy state", () => {
        test("disables enrollment while busy", () => {
            renderCard({ busy: true });

            const button = screen.getByRole("button", {
                name: "Please wait...",
            });

            expect(button).toBeDisabled();

            fireEvent.click(button);

            expect(onEnroll).not.toHaveBeenCalled();
        });

        test("disables re-enrollment while busy", () => {
            renderCard({
                busy: true,
                enrollment: {
                    ...enrollment,
                    status: "CANCELLED",
                },
            });

            const button = screen.getByRole("button", {
                name: "Please wait...",
            });

            expect(button).toBeDisabled();

            fireEvent.click(button);

            expect(onEnroll).not.toHaveBeenCalled();
        });

        test.each([
            "ACTIVE",
            "COMPLETED",
        ])(
            "disables all enrolled-course actions while busy for %s status",
            status => {
                renderCard({
                    busy: true,
                    enrollment: {
                        ...enrollment,
                        status,
                    },
                });

                const viewButton = screen.getByRole("button", {
                    name: "View assessments",
                });

                const cancelButton = screen.getByRole("button", {
                    name: "Unenroll",
                });

                expect(viewButton).toBeDisabled();
                expect(cancelButton).toBeDisabled();

                fireEvent.click(viewButton);
                fireEvent.click(cancelButton);

                expect(onViewAssessments).not.toHaveBeenCalled();
                expect(onCancel).not.toHaveBeenCalled();
            }
        );

        test("enables actions when the busy state ends", () => {
            const props = {
                course,
                enrollment: null,
                onEnroll,
                onCancel,
                onViewAssessments,
            };

            const { rerender } = render(
                <EnrollmentCard
                    {...props}
                    busy={true}
                />
            );

            expect(
                screen.getByRole("button", {
                    name: "Please wait...",
                })
            ).toBeDisabled();

            rerender(
                <EnrollmentCard
                    {...props}
                    busy={false}
                />
            );

            const button = screen.getByRole("button", {
                name: "Enroll now",
            });

            expect(button).toBeEnabled();

            fireEvent.click(button);

            expect(onEnroll).toHaveBeenCalledWith(course.id);
        });
    });

    describe("enrollment dates", () => {
        test.each([
            "ACTIVE",
            "COMPLETED",
            "CANCELLED",
        ])(
            "renders a valid enrollment date for %s status",
            status => {
                renderCard({
                    enrollment: {
                        ...enrollment,
                        status,
                    },
                });

                const formattedDate = new Date(
                    enrollment.enrolledAt
                ).toLocaleDateString();

                expect(
                    screen.getByText(
                        `Enrolled on ${formattedDate}`
                    )
                ).toHaveClass("m4-enrollment-date");
            }
        );

        test("does not render an enrollment date without an enrollment", () => {
            renderCard();

            expect(
                screen.queryByText(/Enrolled on/i)
            ).not.toBeInTheDocument();
        });

        test.each([
            undefined,
            null,
            "",
            "   ",
            "invalid-date",
        ])(
            "does not display an invalid enrollment date %s",
            enrolledAt => {
                renderCard({
                    enrollment: {
                        ...enrollment,
                        enrolledAt,
                    },
                });

                expect(
                    screen.queryByText(/Enrolled on/i)
                ).not.toBeInTheDocument();

                expect(
                    screen.queryByText(/Invalid Date/i)
                ).not.toBeInTheDocument();
            }
        );
    });

    describe("course content navigation", () => {
        test.each(["ACTIVE", "COMPLETED"])("opens content for %s enrollment", status => {
            const onContinueLearning = jest.fn();
            renderCard({ enrollment: { ...enrollment, status }, onContinueLearning });
            fireEvent.click(screen.getByRole("button", { name: "Continue learning" }));
            expect(onContinueLearning).toHaveBeenCalledTimes(1);
            expect(onContinueLearning).toHaveBeenCalledWith(course.id);
        });

        test.each([null, "CANCELLED", "UNKNOWN"])("hides content action for %s status", status => {
            renderCard({ enrollment: status === null ? null : { ...enrollment, status }, onContinueLearning: jest.fn() });
            expect(screen.queryByRole("button", { name: "Continue learning" })).not.toBeInTheDocument();
        });

        test("disables content navigation while busy", () => {
            const onContinueLearning = jest.fn();
            renderCard({ enrollment, busy: true, onContinueLearning });
            const button = screen.getByRole("button", { name: "Continue learning" });
            expect(button).toBeDisabled();
            fireEvent.click(button);
            expect(onContinueLearning).not.toHaveBeenCalled();
        });
    });
});