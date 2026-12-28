import {
    render,
    screen,
    fireEvent,
    waitFor,
    within,
    act,
} from "@testing-library/react";

import MyLearningPage from "../pages/MyLearningPage.jsx";
import { enrollmentService } from "../services/enrollmentService.js";
import { assessmentService } from "../services/assessmentService.js";
import { courseDiscoveryApi } from "../services/courseDiscoveryApi.js";

jest.mock("../services/courseDiscoveryApi.js", () => ({
    courseDiscoveryApi: { getPublishedCourses: jest.fn() },
}));

jest.mock("../services/assessmentService.js", () => ({
    assessmentService: { getMyAttempts: jest.fn(), getAttemptDetails: jest.fn() },
}));
import { USE_MOCK_API } from "../../../config/apiConfig.js";
import { useNavigate } from "react-router-dom";
import { getCourse, searchCoursesPage } from "../../courses/services/courseApi.js";

jest.mock("../services/enrollmentService.js", () => ({
    enrollmentService: {
        getEnrollments: jest.fn(),
        enroll: jest.fn(),
        cancelEnrollment: jest.fn(),
    },
}));

jest.mock("../../../config/apiConfig.js", () => ({
    USE_MOCK_API: true,
}));

jest.mock("react-router-dom", () => ({
    ...jest.requireActual("react-router-dom"),
    useNavigate: jest.fn(),
}));

jest.mock("../../courses/services/courseApi.js", () => ({
    getCourse: jest.fn(),
    searchCoursesPage: jest.fn(),
}));

describe("MyLearningPage", () => {
    const activeEnrollment = {
        id: 25,
        courseId: 101,
        learnerId: 10,
        status: "ACTIVE",
        enrolledAt: "2026-12-01T12:00:00.000Z",
    };

    const completedEnrollment = {
        id: 26,
        courseId: 102,
        learnerId: 10,
        status: "COMPLETED",
        enrolledAt: "2026-12-02T12:00:00.000Z",
    };

    let navigate;
    let confirmSpy;

    beforeEach(() => {
        jest.resetAllMocks();

        getCourse.mockRejectedValue(
            new Error("Course metadata unavailable.")
        );

        require("../../../config/apiConfig.js")
            .USE_MOCK_API = true;

        navigate = jest.fn();

        useNavigate.mockReturnValue(navigate);

        enrollmentService.getEnrollments
            .mockResolvedValue([]);

        enrollmentService.enroll
            .mockResolvedValue(activeEnrollment);

        enrollmentService.cancelEnrollment
            .mockResolvedValue(undefined);

        confirmSpy = jest
            .spyOn(window, "confirm")
            .mockReturnValue(true);
    });

    afterEach(() => {
        confirmSpy.mockRestore();
    });

    test("opens independent live attempt history and returns without a shared route change", async () => {
        require("../../../config/apiConfig.js").USE_MOCK_API = false;
        assessmentService.getMyAttempts.mockResolvedValue([]);
        await renderLoadedPage();
        fireEvent.click(screen.getByRole("button", { name: "View assessment history" }));
        expect(await screen.findByText("No assessments attempted yet.")).toBeInTheDocument();
        expect(assessmentService.getMyAttempts).toHaveBeenCalledTimes(1);
        fireEvent.click(screen.getByRole("button", { name: "Back to My Learning" }));
        expect(screen.getByRole("heading", { name: "Your courses" })).toBeInTheDocument();
        expect(navigate).not.toHaveBeenCalled();
    }, 10000);

    test("does not expose the independent live history action in mock mode", async () => {
        await renderLoadedPage();
        expect(screen.queryByRole("button", { name: "View assessment history" })).not.toBeInTheDocument();
    });

    function deferredPromise() {
        let resolve;
        let reject;

        const promise = new Promise((res, rej) => {
            resolve = res;
            reject = rej;
        });

        return { promise, resolve, reject };
    }

    async function renderLoadedPage(enrollments = []) {
        enrollmentService.getEnrollments
            .mockResolvedValue(enrollments);

        render(<MyLearningPage />);

        await screen.findByRole("heading", {
            name: "Your courses",
        }, { timeout: 5000 });
    }

    function getCourseCard(title) {
        const heading = screen.getByRole("heading", {
            name: title,
        });

        return within(heading.closest("article"));
    }

    function expectMetric(label, value) {
        const metric = screen
            .getByText(label, { exact: true })
            .closest(".m4-summary-metric");

        expect(metric).toBeInTheDocument();

        expect(
            within(metric).getByText(String(value), {
                exact: true,
            })
        ).toBeInTheDocument();
    }

    describe("live catalogue navigation", () => {
        test("links an empty My Learning page to the M2 catalogue without automatically loading a second catalogue", async () => {
            require("../../../config/apiConfig.js").USE_MOCK_API = false;
            await renderLoadedPage();
            expect(screen.getByRole("button", { name: "Browse published courses" })).toBeInTheDocument();
            expect(screen.queryByRole("heading", { name: "Explore courses" })).not.toBeInTheDocument();
            fireEvent.click(screen.getByRole("button", { name: "Explore course catalogue" }));
            expect(navigate).toHaveBeenCalledWith("/courses");
            expect(courseDiscoveryApi.getPublishedCourses).not.toHaveBeenCalled();
            expect(searchCoursesPage).not.toHaveBeenCalled();
        });

        test("keeps live My Learning limited to enrolled courses until browsing is requested", async () => {
            require("../../../config/apiConfig.js").USE_MOCK_API = false;
            await renderLoadedPage([activeEnrollment]);
            expect(screen.getByRole("heading", { name: "Course #101" })).toBeInTheDocument();
            expect(screen.getByRole("button", { name: "Browse published courses" })).toBeInTheDocument();
            expect(screen.queryByRole("heading", { name: "Explore courses" })).not.toBeInTheDocument();
            expect(screen.queryByRole("button", { name: "Enroll now" })).not.toBeInTheDocument();
            expect(courseDiscoveryApi.getPublishedCourses).not.toHaveBeenCalled();
            expect(searchCoursesPage).not.toHaveBeenCalled();
        });

        test("loads the live published catalogue on demand and excludes enrolled courses from discovery", async () => {
            require("../../../config/apiConfig.js").USE_MOCK_API = false;
            courseDiscoveryApi.getPublishedCourses.mockResolvedValue([
                { id: 101, title: "Already enrolled", description: "An enrolled course." },
                { id: 103, title: "Published course", description: "A new course." },
            ]);
            await renderLoadedPage([activeEnrollment]);

            expect(courseDiscoveryApi.getPublishedCourses).not.toHaveBeenCalled();
            fireEvent.click(screen.getByRole("button", { name: "Browse published courses" }));

            expect(await screen.findByRole("heading", { name: "Published course" })).toBeInTheDocument();
            expect(screen.getByRole("heading", { name: "Explore courses" })).toBeInTheDocument();
            expect(screen.getByRole("heading", { name: "Course #101" })).toBeInTheDocument();
            expect(screen.queryByRole("heading", { name: "Already enrolled" })).not.toBeInTheDocument();
            expect(screen.getAllByRole("button", { name: "Enroll now" })).toHaveLength(1);
            expect(getCourseCard("Published course").getByRole("button", { name: "Enroll now" })).toBeEnabled();
            expect(courseDiscoveryApi.getPublishedCourses).toHaveBeenCalledTimes(1);
        });
    });

    describe("initial rendering and loading", () => {
        test("renders the page heading and description", async () => {
            await renderLoadedPage();

            expect(
                screen.getByRole("heading", {
                    level: 1,
                    name: "My learning.",
                })
            ).toBeInTheDocument();

            expect(
                screen.getByText(
                    "Keep building your skills, one course at a time."
                )
            ).toBeInTheDocument();
        });

        test("uses the reusable page header", async () => {
            await renderLoadedPage();

            expect(
                screen.getByRole("heading", {
                    level: 1,
                }).closest("header")
            ).toHaveClass("m4-page-header--structured");
        });

        test("displays the mock-mode preview notice", async () => {
            await renderLoadedPage();

            expect(
                screen.getByText(
                    "Preview mode — sample course data"
                )
            ).toBeInTheDocument();
        });

        test("requests enrollments on initial load", async () => {
            await renderLoadedPage();

            expect(
                enrollmentService.getEnrollments
            ).toHaveBeenCalledTimes(1);
        });

        test("displays the reusable loading state while waiting", async () => {
            const pending = deferredPromise();

            enrollmentService.getEnrollments
                .mockReturnValue(pending.promise);

            render(<MyLearningPage />);

            expect(
                screen.getByRole("status")
            ).toHaveClass("m4-loading-state");

            expect(
                screen.getByText("Loading your courses...")
            ).toBeInTheDocument();

            expect(
                screen.queryByRole("heading", {
                    name: "Your courses",
                })
            ).not.toBeInTheDocument();

            expect(
                screen.queryByText("Enrolled courses")
            ).not.toBeInTheDocument();

            await act(async () => {
                pending.resolve([]);
            });

            expect(
                screen.queryByText("Loading your courses...")
            ).not.toBeInTheDocument();

            expect(
                screen.getByRole("heading", {
                    name: "Your courses",
                })
            ).toBeInTheDocument();
        });

        test("renders the reusable empty state when no courses are enrolled", async () => {
            await renderLoadedPage();

            expect(
                screen.getByRole("heading", {
                    name: "Your learning journey starts here.",
                }).closest(".m4-empty-state")
            ).toHaveClass("m4-card");

            expect(
                screen.getByText(
                    "Enroll in a course to get started."
                )
            ).toBeInTheDocument();
        });

        test("displays all three sample courses when unenrolled", async () => {
            await renderLoadedPage();

            expect(
                screen.getByRole("heading", {
                    name: "Explore courses",
                })
            ).toBeInTheDocument();

            expect(
                screen.getAllByRole("button", {
                    name: "Enroll now",
                })
            ).toHaveLength(3);
        });
    });

    describe("enrollment display and summary metrics", () => {
        test("displays zero-valued summary metrics", async () => {
            await renderLoadedPage();

            expectMetric("Enrolled courses", 0);
            expectMetric("Active courses", 0);
            expectMetric("Completed courses", 0);
        });

        test("calculates active enrollment metrics", async () => {
            await renderLoadedPage([activeEnrollment]);

            expectMetric("Enrolled courses", 1);
            expectMetric("Active courses", 1);
            expectMetric("Completed courses", 0);
        });

        test("calculates completed enrollment metrics", async () => {
            await renderLoadedPage([
                completedEnrollment,
            ]);

            expectMetric("Enrolled courses", 1);
            expectMetric("Active courses", 0);
            expectMetric("Completed courses", 1);
        });

        test("calculates mixed enrollment metrics", async () => {
            await renderLoadedPage([
                activeEnrollment,
                completedEnrollment,
            ]);

            expectMetric("Enrolled courses", 2);
            expectMetric("Active courses", 1);
            expectMetric("Completed courses", 1);
        });

        test("does not count cancelled records as active enrollments", async () => {
            await renderLoadedPage([
                activeEnrollment,
                {
                    ...completedEnrollment,
                    status: "CANCELLED",
                },
            ]);

            expectMetric("Enrolled courses", 1);
            expectMetric("Active courses", 1);
            expectMetric("Completed courses", 0);
        });

        test("does not count unknown statuses as active enrollments", async () => {
            await renderLoadedPage([
                {
                    ...activeEnrollment,
                    status: "INVALID",
                },
            ]);

            expectMetric("Enrolled courses", 0);
            expectMetric("Active courses", 0);
            expectMetric("Completed courses", 0);
        });

        test("renders enrolled and available course actions", async () => {
            await renderLoadedPage([activeEnrollment]);

            expect(
                getCourseCard("Java Fundamentals")
                    .getByRole("button", {
                        name: "View assessments",
                    })
            ).toBeEnabled();

            expect(
                getCourseCard("Foundations of SQL")
                    .getByRole("button", {
                        name: "Enroll now",
                    })
            ).toBeEnabled();
        });

        test("does not duplicate an enrolled course", async () => {
            await renderLoadedPage([activeEnrollment]);

            expect(
                screen.getAllByRole("heading", {
                    name: "Java Fundamentals",
                })
            ).toHaveLength(1);
        });

        test("hides the empty state when courses are enrolled", async () => {
            await renderLoadedPage([activeEnrollment]);

            expect(
                screen.queryByText(
                    "Your learning journey starts here."
                )
            ).not.toBeInTheDocument();
        });

        test("hides Explore courses when all sample courses are enrolled", async () => {
            await renderLoadedPage([
                activeEnrollment,
                completedEnrollment,
                {
                    ...activeEnrollment,
                    id: 27,
                    courseId: 103,
                },
            ]);

            expect(
                screen.queryByRole("heading", {
                    name: "Explore courses",
                })
            ).not.toBeInTheDocument();
        });
    });

    describe("loading failures and retry", () => {
        test("displays loading errors using FeedbackMessage", async () => {
            enrollmentService.getEnrollments
                .mockRejectedValue(
                    new Error("Unable to load enrollments.")
                );

            render(<MyLearningPage />);

            const alert = await screen.findByRole("alert");

            expect(alert).toHaveTextContent(
                "Unable to load enrollments."
            );

            expect(alert).toHaveClass(
                "m4-feedback-message",
                "m4-feedback-message--error"
            );
        });

        test("does not display course content after initial loading fails", async () => {
            enrollmentService.getEnrollments
                .mockRejectedValue(new Error("Network error."));

            render(<MyLearningPage />);

            await screen.findByRole("alert");

            expect(
                screen.queryByRole("heading", {
                    name: "Your courses",
                })
            ).not.toBeInTheDocument();

            expect(
                screen.queryByRole("heading", {
                    name: "Explore courses",
                })
            ).not.toBeInTheDocument();

            expect(
                screen.queryByText("Enrolled courses")
            ).not.toBeInTheDocument();
        });

        test("provides a retry action after loading fails", async () => {
            enrollmentService.getEnrollments
                .mockRejectedValue(new Error("Network error."));

            render(<MyLearningPage />);

            expect(
                await screen.findByRole("button", {
                    name: "Try again",
                })
            ).toBeEnabled();
        });

        test("successfully retries a failed loading request", async () => {
            enrollmentService.getEnrollments
                .mockRejectedValueOnce(
                    new Error("Network error.")
                )
                .mockResolvedValueOnce([
                    activeEnrollment,
                ]);

            render(<MyLearningPage />);

            fireEvent.click(
                await screen.findByRole("button", {
                    name: "Try again",
                })
            );

            await screen.findByRole("heading", {
                name: "Your courses",
            }, { timeout: 5000 });

            expect(
                enrollmentService.getEnrollments
            ).toHaveBeenCalledTimes(2);

            expect(
                screen.queryByRole("alert")
            ).not.toBeInTheDocument();

            expectMetric("Enrolled courses", 1);
        });

        test("continues to display a retry action if retry fails", async () => {
            enrollmentService.getEnrollments
                .mockRejectedValueOnce(
                    new Error("First failure.")
                )
                .mockRejectedValueOnce(
                    new Error("Second failure.")
                );

            render(<MyLearningPage />);

            fireEvent.click(
                await screen.findByRole("button", {
                    name: "Try again",
                })
            );

            expect(
                await screen.findByText("Second failure.")
            ).toBeInTheDocument();

            expect(
                screen.getByRole("button", {
                    name: "Try again",
                })
            ).toBeEnabled();
        });

        test.each([
            null,
            undefined,
            {},
            new Error(""),
            new Error("   "),
        ])(
            "provides a fallback loading error for %p",
            error => {
                enrollmentService.getEnrollments
                    .mockRejectedValue(error);

                render(<MyLearningPage />);

                return screen.findByRole("alert")
                    .then(alert => {
                        expect(alert).toHaveTextContent(
                            "Unable to load your courses. Please try again."
                        );
                    });
            }
        );
    });

    describe("enrollment operations", () => {
        test("requires confirmation before enrolling", async () => {
            await renderLoadedPage();
            confirmSpy.mockReturnValue(false);
            const card = getCourseCard("Java Fundamentals");
            fireEvent.click(card.getByRole("button", { name: "Enroll now" }));
            expect(confirmSpy).toHaveBeenCalledWith("Are you sure you want to enroll in this course?");
            expect(enrollmentService.enroll).not.toHaveBeenCalled();
            expect(card.getByRole("button", { name: "Enroll now" })).toBeEnabled();
        });
        test("enrolls using the selected course ID", async () => {
            await renderLoadedPage();

            fireEvent.click(
                getCourseCard("Java Fundamentals")
                    .getByRole("button", {
                        name: "Enroll now",
                    })
            );

            await screen.findByText(
                "Successfully enrolled in the course."
            );

            expect(
                enrollmentService.enroll
            ).toHaveBeenCalledTimes(1);

            expect(
                enrollmentService.enroll
            ).toHaveBeenCalledWith(101);
            expect(confirmSpy).toHaveBeenCalledWith("Are you sure you want to enroll in this course?");
        });

        test("updates the card and metrics after enrollment", async () => {
            await renderLoadedPage();

            fireEvent.click(
                getCourseCard("Java Fundamentals")
                    .getByRole("button", {
                        name: "Enroll now",
                    })
            );

            await screen.findByText(
                "Successfully enrolled in the course."
            );

            expectMetric("Enrolled courses", 1);
            expectMetric("Active courses", 1);

            expect(
                getCourseCard("Java Fundamentals")
                    .getByRole("button", {
                        name: "View assessments",
                    })
            ).toBeEnabled();
        });

        test("displays enrollment success using FeedbackMessage", async () => {
            await renderLoadedPage();

            fireEvent.click(
                getCourseCard("Java Fundamentals")
                    .getByRole("button", {
                        name: "Enroll now",
                    })
            );

            await screen.findByText(
                "Successfully enrolled in the course."
            );

            expect(
                screen.getByRole("status")
            ).toHaveClass(
                "m4-feedback-message--success"
            );
        });

        test("only disables the affected course while enrolling", async () => {
            const pending = deferredPromise();

            enrollmentService.enroll
                .mockReturnValue(pending.promise);

            await renderLoadedPage();

            fireEvent.click(
                getCourseCard("Java Fundamentals")
                    .getByRole("button", {
                        name: "Enroll now",
                    })
            );

            expect(
                getCourseCard("Java Fundamentals")
                    .getByRole("button", {
                        name: "Please wait...",
                    })
            ).toBeDisabled();

            expect(
                getCourseCard("Foundations of SQL")
                    .getByRole("button", {
                        name: "Enroll now",
                    })
            ).toBeEnabled();

            await act(async () => {
                pending.resolve(activeEnrollment);
            });

            expect(
                getCourseCard("Java Fundamentals")
                    .getByRole("button", {
                        name: "View assessments",
                    })
            ).toBeEnabled();
        });

        test("prevents repeated enrollment while a request is pending", async () => {
            const pending = deferredPromise();

            enrollmentService.enroll
                .mockReturnValue(pending.promise);

            await renderLoadedPage();

            fireEvent.click(
                getCourseCard("Java Fundamentals")
                    .getByRole("button", {
                        name: "Enroll now",
                    })
            );

            fireEvent.click(
                getCourseCard("Java Fundamentals")
                    .getByRole("button", {
                        name: "Please wait...",
                    })
            );

            expect(
                enrollmentService.enroll
            ).toHaveBeenCalledTimes(1);

            await act(async () => {
                pending.resolve(activeEnrollment);
            });
        });

        test("preserves existing enrollments when enrollment fails", async () => {
            enrollmentService.enroll
                .mockRejectedValue(
                    new Error("Enrollment failed.")
                );

            await renderLoadedPage([activeEnrollment]);

            fireEvent.click(
                getCourseCard("Foundations of SQL")
                    .getByRole("button", {
                        name: "Enroll now",
                    })
            );

            expect(
                await screen.findByRole("alert")
            ).toHaveTextContent("Enrollment failed.");

            expectMetric("Enrolled courses", 1);

            expect(
                getCourseCard("Java Fundamentals")
                    .getByRole("button", {
                        name: "View assessments",
                    })
            ).toBeEnabled();

            expect(
                getCourseCard("Foundations of SQL")
                    .getByRole("button", {
                        name: "Enroll now",
                    })
            ).toBeEnabled();
        });

        test("provides a fallback enrollment error", async () => {
            enrollmentService.enroll
                .mockRejectedValue({});

            await renderLoadedPage();

            fireEvent.click(
                getCourseCard("Java Fundamentals")
                    .getByRole("button", {
                        name: "Enroll now",
                    })
            );

            expect(
                await screen.findByRole("alert")
            ).toHaveTextContent(
                "Unable to enroll in this course. Please try again."
            );
        });

        test("clears previous errors when enrollment is retried successfully", async () => {
            enrollmentService.enroll
                .mockRejectedValueOnce(
                    new Error("Enrollment failed.")
                )
                .mockResolvedValueOnce(activeEnrollment);

            await renderLoadedPage();

            fireEvent.click(
                getCourseCard("Java Fundamentals")
                    .getByRole("button", {
                        name: "Enroll now",
                    })
            );

            await screen.findByRole("alert");

            fireEvent.click(
                getCourseCard("Java Fundamentals")
                    .getByRole("button", {
                        name: "Enroll now",
                    })
            );

            await screen.findByText(
                "Successfully enrolled in the course."
            );

            expect(
                screen.queryByRole("alert")
            ).not.toBeInTheDocument();
        });

        test("supports independent pending enrollment operations", async () => {
            const first = deferredPromise();
            const second = deferredPromise();

            enrollmentService.enroll
                .mockReturnValueOnce(first.promise)
                .mockReturnValueOnce(second.promise);

            await renderLoadedPage();

            fireEvent.click(
                getCourseCard("Java Fundamentals")
                    .getByRole("button", {
                        name: "Enroll now",
                    })
            );

            fireEvent.click(
                getCourseCard("Foundations of SQL")
                    .getByRole("button", {
                        name: "Enroll now",
                    })
            );

            expect(
                enrollmentService.enroll
            ).toHaveBeenCalledTimes(2);

            await act(async () => {
                first.resolve(activeEnrollment);
            });

            expect(
                getCourseCard("Foundations of SQL")
                    .getByRole("button", {
                        name: "Please wait...",
                    })
            ).toBeDisabled();

            await act(async () => {
                second.resolve({
                    ...completedEnrollment,
                    status: "ACTIVE",
                });
            });

            expectMetric("Enrolled courses", 2);
            expectMetric("Active courses", 2);
        });
    });

    describe("cancellation operations", () => {
        test("requests confirmation before cancellation", async () => {
            confirmSpy.mockReturnValue(false);

            await renderLoadedPage([activeEnrollment]);

            fireEvent.click(
                getCourseCard("Java Fundamentals")
                    .getByRole("button", {
                        name: "Unenroll",
                    })
            );

            expect(confirmSpy).toHaveBeenCalledWith(
                "Are you sure you want to unenroll from this course?"
            );

            expect(
                enrollmentService.cancelEnrollment
            ).not.toHaveBeenCalled();
        });

        test("preserves enrollment when confirmation is declined", async () => {
            confirmSpy.mockReturnValue(false);

            await renderLoadedPage([activeEnrollment]);

            fireEvent.click(
                getCourseCard("Java Fundamentals")
                    .getByRole("button", {
                        name: "Unenroll",
                    })
            );

            expectMetric("Enrolled courses", 1);

            expect(
                getCourseCard("Java Fundamentals")
                    .getByRole("button", {
                        name: "View assessments",
                    })
            ).toBeEnabled();
        });

        test("cancels using the enrollment ID", async () => {
            await renderLoadedPage([activeEnrollment]);

            fireEvent.click(
                getCourseCard("Java Fundamentals")
                    .getByRole("button", {
                        name: "Unenroll",
                    })
            );

            await screen.findByText(
                "Enrollment cancelled successfully."
            );

            expect(
                enrollmentService.cancelEnrollment
            ).toHaveBeenCalledTimes(1);

            expect(
                enrollmentService.cancelEnrollment
            ).toHaveBeenCalledWith(25);
        });

        test("updates course actions and metrics after cancellation", async () => {
            await renderLoadedPage([activeEnrollment]);

            fireEvent.click(
                getCourseCard("Java Fundamentals")
                    .getByRole("button", {
                        name: "Unenroll",
                    })
            );

            await screen.findByText(
                "Enrollment cancelled successfully."
            );

            expectMetric("Enrolled courses", 0);
            expectMetric("Active courses", 0);

            expect(
                getCourseCard("Java Fundamentals")
                    .getByRole("button", {
                        name: "Enroll now",
                    })
            ).toBeEnabled();

            expect(
                screen.getByText(
                    "Your learning journey starts here."
                )
            ).toBeInTheDocument();
        });

        test("only disables the affected course during cancellation", async () => {
            const pending = deferredPromise();

            enrollmentService.cancelEnrollment
                .mockReturnValue(pending.promise);

            await renderLoadedPage([
                activeEnrollment,
                completedEnrollment,
            ]);

            fireEvent.click(
                getCourseCard("Java Fundamentals")
                    .getByRole("button", {
                        name: "Unenroll",
                    })
            );

            expect(
                getCourseCard("Java Fundamentals")
                    .getByRole("button", {
                        name: "Unenroll",
                    })
            ).toBeDisabled();

            expect(
                getCourseCard("Java Fundamentals")
                    .getByRole("button", {
                        name: "View assessments",
                    })
            ).toBeDisabled();

            expect(
                getCourseCard("Foundations of SQL")
                    .getByRole("button", {
                        name: "Unenroll",
                    })
            ).toBeEnabled();

            await act(async () => {
                pending.resolve(undefined);
            });
        });

        test("preserves enrollment after cancellation fails", async () => {
            enrollmentService.cancelEnrollment
                .mockRejectedValue(
                    new Error("Cancellation failed.")
                );

            await renderLoadedPage([activeEnrollment]);

            fireEvent.click(
                getCourseCard("Java Fundamentals")
                    .getByRole("button", {
                        name: "Unenroll",
                    })
            );

            expect(
                await screen.findByRole("alert")
            ).toHaveTextContent("Cancellation failed.");

            expectMetric("Enrolled courses", 1);

            expect(
                getCourseCard("Java Fundamentals")
                    .getByRole("button", {
                        name: "Unenroll",
                    })
            ).toBeEnabled();
        });

        test("provides a fallback cancellation error", async () => {
            enrollmentService.cancelEnrollment
                .mockRejectedValue({});

            await renderLoadedPage([activeEnrollment]);

            fireEvent.click(
                getCourseCard("Java Fundamentals")
                    .getByRole("button", {
                        name: "Unenroll",
                    })
            );

            expect(
                await screen.findByRole("alert")
            ).toHaveTextContent(
                "Unable to cancel this enrollment. Please try again."
            );
        });

        test("supports re-enrollment after cancellation", async () => {
            await renderLoadedPage([activeEnrollment]);

            fireEvent.click(
                getCourseCard("Java Fundamentals")
                    .getByRole("button", {
                        name: "Unenroll",
                    })
            );

            await screen.findByText(
                "Enrollment cancelled successfully."
            );

            fireEvent.click(
                getCourseCard("Java Fundamentals")
                    .getByRole("button", {
                        name: "Enroll now",
                    })
            );

            await screen.findByText(
                "Successfully enrolled in the course."
            );

            expectMetric("Enrolled courses", 1);

            expect(
                screen.queryByText(
                    "Enrollment cancelled successfully."
                )
            ).not.toBeInTheDocument();

            expect(
                screen.getAllByRole("heading", {
                    name: "Java Fundamentals",
                })
            ).toHaveLength(1);
        });
    });

    describe("assessment navigation", () => {
        test.each([
            ["ACTIVE", 101],
            ["COMPLETED", 101],
        ])(
            "navigates to assessments for %s enrollment",
            async (status, courseId) => {
                await renderLoadedPage([
                    {
                        ...activeEnrollment,
                        status,
                    },
                ]);

                fireEvent.click(
                    getCourseCard("Java Fundamentals")
                        .getByRole("button", {
                            name: "View assessments",
                        })
                );

                expect(navigate).toHaveBeenCalledTimes(1);

                expect(navigate).toHaveBeenCalledWith(
                    `/my-learning/${courseId}/assessments`
                );
            }
        );
    });

    describe("real API mode", () => {
        beforeEach(() => {
            require("../../../config/apiConfig.js")
                .USE_MOCK_API = false;
        });

        test("does not display the mock-mode notice", async () => {
            await renderLoadedPage([activeEnrollment]);

            expect(
                screen.queryByText(
                    "Preview mode — sample course data"
                )
            ).not.toBeInTheDocument();
        });

        test("displays enrolled course fallback information", async () => {
            await renderLoadedPage([activeEnrollment]);

            expect(
                screen.getByRole("heading", {
                    name: "Course #101",
                })
            ).toBeInTheDocument();

            expect(
                screen.getByText("Your enrolled course.")
            ).toBeInTheDocument();

            expect(
                screen.queryByRole("heading", {
                    name: "Java Fundamentals",
                })
            ).not.toBeInTheDocument();
        });

        test("does not display mock catalogue courses", async () => {
            await renderLoadedPage();

            expect(
                screen.queryByRole("heading", {
                    name: "Explore courses",
                })
            ).not.toBeInTheDocument();

            expect(
                screen.queryByRole("button", {
                    name: "Enroll now",
                })
            ).not.toBeInTheDocument();
        });

        test("displays multiple enrolled courses in real API mode", async () => {
            await renderLoadedPage([
                activeEnrollment,
                completedEnrollment,
            ]);

            expect(
                screen.getByRole("heading", {
                    name: "Course #101",
                })
            ).toBeInTheDocument();

            expect(
                screen.getByRole("heading", {
                    name: "Course #102",
                })
            ).toBeInTheDocument();

            expectMetric("Enrolled courses", 2);
        });
    });

        describe("course metadata integration", () => {
        const javaCourse = {
            id: 101,
            title: "Introduction to Java",
            categoryName: "Development",
            description: "Learn Java programming.",
        };

        const sqlCourse = {
            id: 102,
            title: "Introduction to SQL",
            categoryName: "Data",
            description: "Learn relational databases.",
        };

        test("does not request real course metadata in mock mode", async () => {
            await renderLoadedPage([activeEnrollment]);

            expect(getCourse).not.toHaveBeenCalled();

            expect(
                screen.getByRole("heading", {
                    name: "Java Fundamentals",
                })
            ).toBeInTheDocument();
        });

        test("retrieves metadata for enrolled courses in real API mode", async () => {
            require("../../../config/apiConfig.js")
                .USE_MOCK_API = false;

            getCourse.mockResolvedValue(javaCourse);

            await renderLoadedPage([activeEnrollment]);

            expect(getCourse).toHaveBeenCalledTimes(1);

            expect(getCourse).toHaveBeenCalledWith(101);
        });

        test("displays actual course metadata in real API mode", async () => {
            require("../../../config/apiConfig.js")
                .USE_MOCK_API = false;

            getCourse.mockResolvedValue(javaCourse);

            await renderLoadedPage([activeEnrollment]);

            const card = getCourseCard(
                "Introduction to Java"
            );

            expect(
                card.getByText("Development")
            ).toBeInTheDocument();

            expect(
                card.getByText("Learn Java programming.")
            ).toBeInTheDocument();

            expect(
                screen.queryByRole("heading", {
                    name: "Course #101",
                })
            ).not.toBeInTheDocument();
        });

        test("loads metadata for multiple enrolled courses", async () => {
            require("../../../config/apiConfig.js")
                .USE_MOCK_API = false;

            getCourse
                .mockResolvedValueOnce(javaCourse)
                .mockResolvedValueOnce(sqlCourse);

            await renderLoadedPage([
                activeEnrollment,
                completedEnrollment,
            ]);

            expect(getCourse).toHaveBeenCalledTimes(2);

            expect(getCourse).toHaveBeenCalledWith(101);
            expect(getCourse).toHaveBeenCalledWith(102);

            expect(
                screen.getByRole("heading", {
                    name: "Introduction to Java",
                })
            ).toBeInTheDocument();

            expect(
                screen.getByRole("heading", {
                    name: "Introduction to SQL",
                })
            ).toBeInTheDocument();

            expectMetric("Enrolled courses", 2);
        });

        test("preserves successful metadata when another course fails", async () => {
            require("../../../config/apiConfig.js")
                .USE_MOCK_API = false;

            getCourse
                .mockResolvedValueOnce(javaCourse)
                .mockRejectedValueOnce(
                    new Error("Course unavailable.")
                );

            await renderLoadedPage([
                activeEnrollment,
                completedEnrollment,
            ]);

            expect(
                screen.getByRole("heading", {
                    name: "Introduction to Java",
                })
            ).toBeInTheDocument();

            expect(
                screen.getByRole("heading", {
                    name: "Course #102",
                })
            ).toBeInTheDocument();

            expect(
                screen.queryByRole("alert")
            ).not.toBeInTheDocument();

            expectMetric("Enrolled courses", 2);
        });

        test("remains in the loading state until metadata retrieval completes", async () => {
            require("../../../config/apiConfig.js")
                .USE_MOCK_API = false;

            const pending = deferredPromise();

            enrollmentService.getEnrollments
                .mockResolvedValue([activeEnrollment]);

            getCourse.mockReturnValue(pending.promise);

            render(<MyLearningPage />);

            await waitFor(() => {
                expect(getCourse).toHaveBeenCalledWith(101);
            });

            expect(
                screen.getByText("Loading your courses...")
            ).toBeInTheDocument();

            expect(
                screen.queryByText("Enrolled courses")
            ).not.toBeInTheDocument();

            await act(async () => {
                pending.resolve(javaCourse);
            });

            expect(
                screen.getByRole("heading", {
                    name: "Introduction to Java",
                })
            ).toBeInTheDocument();

            expect(
                screen.queryByText("Loading your courses...")
            ).not.toBeInTheDocument();
        });

        test("does not request metadata when enrollment retrieval fails", async () => {
            require("../../../config/apiConfig.js")
                .USE_MOCK_API = false;

            enrollmentService.getEnrollments
                .mockRejectedValue(
                    new Error("Enrollment request failed.")
                );

            render(<MyLearningPage />);

            await screen.findByRole("alert");

            expect(getCourse).not.toHaveBeenCalled();
        });

        test("retrieves metadata after a successful loading retry", async () => {
            require("../../../config/apiConfig.js")
                .USE_MOCK_API = false;

            enrollmentService.getEnrollments
                .mockRejectedValueOnce(
                    new Error("Network error.")
                )
                .mockResolvedValueOnce([
                    activeEnrollment,
                ]);

            getCourse.mockResolvedValue(javaCourse);

            render(<MyLearningPage />);

            fireEvent.click(
                await screen.findByRole("button", {
                    name: "Try again",
                })
            );

            expect(
                await screen.findByRole("heading", {
                    name: "Introduction to Java",
                })
            ).toBeInTheDocument();

            expect(getCourse).toHaveBeenCalledTimes(1);

            expect(
                screen.queryByRole("alert")
            ).not.toBeInTheDocument();
        });

        test("uses the enrollment course ID when navigating with real metadata", async () => {
            require("../../../config/apiConfig.js")
                .USE_MOCK_API = false;

            getCourse.mockResolvedValue({
                ...javaCourse,
                id: "101",
            });

            await renderLoadedPage([activeEnrollment]);

            fireEvent.click(
                getCourseCard("Introduction to Java")
                    .getByRole("button", {
                        name: "View assessments",
                    })
            );

            expect(navigate).toHaveBeenCalledWith(
                "/my-learning/101/assessments"
            );
        });

        test("live mode does not offer the unsupported cancellation endpoint", async () => {
            require("../../../config/apiConfig.js").USE_MOCK_API = false;
            getCourse.mockResolvedValue(javaCourse);
            await renderLoadedPage([activeEnrollment]);
            expect(screen.queryByRole("button", {name:"Unenroll"})).not.toBeInTheDocument();
            expectMetric("Enrolled courses", 1);
            expect(enrollmentService.cancelEnrollment).not.toHaveBeenCalled();
        });

        test("does not reload mock catalogue metadata after enrollment", async () => {
            await renderLoadedPage();

            fireEvent.click(
                getCourseCard("Java Fundamentals")
                    .getByRole("button", {
                        name: "Enroll now",
                    })
            );

            await screen.findByText(
                "Successfully enrolled in the course."
            );

            expect(getCourse).not.toHaveBeenCalled();

            expect(
                getCourseCard("Java Fundamentals")
                    .getByRole("button", {
                        name: "View assessments",
                    })
            ).toBeEnabled();
        });
    });

    describe("M3 content navigation", () => {
        test("navigates to the selected enrolled course's content using its course ID", async () => {
            require("../../../config/apiConfig.js").USE_MOCK_API = false;
            await renderLoadedPage([activeEnrollment, completedEnrollment]);
            fireEvent.click(getCourseCard("Course #101").getByRole("button", { name: "Continue learning" }));
            expect(navigate).toHaveBeenLastCalledWith("/my-learning/101/content");
            fireEvent.click(getCourseCard("Course #102").getByRole("button", { name: "Continue learning" }));
            expect(navigate).toHaveBeenLastCalledWith("/my-learning/102/content");
        });

        test("does not offer content navigation for unenrolled mock courses", async () => {
            await renderLoadedPage();
            expect(screen.queryByRole("button", { name: "Continue learning" })).not.toBeInTheDocument();
        });
    });
});