import {
    render,
    screen,
    fireEvent,
    within,
    waitFor,
    act,
} from "@testing-library/react";

import TrainerAssessmentsPage from
    "../pages/TrainerAssessmentsPage.jsx";

import { assessmentService } from
    "../services/assessmentService.js";

import { courseDiscoveryApi } from "../services/courseDiscoveryApi.js";
jest.mock("../services/courseDiscoveryApi.js", () => ({ courseDiscoveryApi: { getTrainerCourses: jest.fn() } }));

jest.mock("../services/assessmentService.js", () => ({
    assessmentService: {
        getCourseAssessments: jest.fn(),
        getAssessment: jest.fn(),
        createAssessment: jest.fn(),
        addQuestion: jest.fn(),
        addOption: jest.fn(),
        publishAssessment: jest.fn(),
        closeAssessment: jest.fn(),
    },
}));

jest.mock("../../../config/apiConfig.js", () => ({
    USE_MOCK_API: true,
}));

describe("TrainerAssessmentsPage", () => {
    const publishedAssessment = {
        id: 1,
        courseId: 101,
        title: "Java Fundamentals Quiz",
        description: "Test your Java knowledge.",
        passingPercentage: 70,
        status: "PUBLISHED",
    };

    const draftAssessment = {
        id: 2,
        courseId: 101,
        title: "Java Practice Assessment",
        description: "Practice Java concepts.",
        passingPercentage: 75,
        status: "DRAFT",
    };

    const sqlAssessment = {
        id: 3,
        courseId: 102,
        title: "SQL Fundamentals Quiz",
        description: "Test your SQL knowledge.",
        passingPercentage: 80,
        status: "CLOSED",
    };

    const javaAssessments = [
        publishedAssessment,
        draftAssessment,
    ];

    function deferredPromise() {
        let resolve;
        let reject;

        const promise = new Promise((res, rej) => {
            resolve = res;
            reject = rej;
        });

        return { promise, resolve, reject };
    }

    function getCourseSelector() {
        return screen.getByRole("combobox", {
            name: "Course",
        });
    }

    function getAssessmentCard(title) {
        return screen.getByRole("heading", {
            name: title,
            level: 3,
        }).closest("article");
    }

    async function renderLoadedPage() {
        const result = render(
            <TrainerAssessmentsPage />
        );

        await screen.findByRole("heading", {
            name: publishedAssessment.title,
            level: 3,
        });

        return result;
    }

    beforeEach(() => {
        jest.resetAllMocks();

        require("../../../config/apiConfig.js")
            .USE_MOCK_API = true;

        assessmentService.getCourseAssessments
            .mockResolvedValue(javaAssessments);

        assessmentService.getAssessment
            .mockResolvedValue({
                assessment: publishedAssessment,
                questions: [],
            });
    });

    describe("initial rendering and loading", () => {
        test("renders the trainer assessment page heading", async () => {
            render(<TrainerAssessmentsPage />);

            expect(
                screen.getByRole("heading", {
                    name: "Manage assessments.",
                    level: 1,
                })
            ).toBeInTheDocument();

            await waitFor(() => {
                expect(
                    assessmentService.getCourseAssessments
                ).toHaveBeenCalledWith(101);
            });

            await screen.findByRole("heading", {
                name: publishedAssessment.title,
            });
        });

        test("loads the default Java course", async () => {
            await renderLoadedPage();

            expect(
                assessmentService.getCourseAssessments
            ).toHaveBeenCalledTimes(1);

            expect(
                assessmentService.getCourseAssessments
            ).toHaveBeenCalledWith(101);
        });

        test("uses the reusable CourseSelector", async () => {
            await renderLoadedPage();

            expect(
                getCourseSelector()
                    .closest(".m4-course-selector")
            ).toBeInTheDocument();
        });

        test("displays the default selected course", async () => {
            await renderLoadedPage();

            expect(
                getCourseSelector()
            ).toHaveValue("101");
        });

        test("renders all three demo courses", async () => {
            await renderLoadedPage();

            const selector = getCourseSelector();

            expect(
                within(selector).getByRole("option", {
                    name: "Java Fundamentals",
                })
            ).toBeInTheDocument();

            expect(
                within(selector).getByRole("option", {
                    name: "Foundations of SQL",
                })
            ).toBeInTheDocument();

            expect(
                within(selector).getByRole("option", {
                    name: "Build with JavaScript",
                })
            ).toBeInTheDocument();
        });

        test("uses the reusable LoadingState while loading", async () => {
            const pending = deferredPromise();

            assessmentService.getCourseAssessments
                .mockReturnValueOnce(pending.promise);

            render(<TrainerAssessmentsPage />);

            expect(
                screen.getByRole("status", {
                    busy: true,
                })
            ).toBeInTheDocument();

            expect(
                screen.queryByRole("article")
            ).not.toBeInTheDocument();

            await act(async () => {
                pending.resolve(javaAssessments);
            });

            expect(
                screen.queryByRole("status", {
                    busy: true,
                })
            ).not.toBeInTheDocument();
        });

        test("disables course selection during loading", async () => {
            const pending = deferredPromise();

            assessmentService.getCourseAssessments
                .mockReturnValueOnce(pending.promise);

            render(<TrainerAssessmentsPage />);

            expect(
                getCourseSelector()
            ).toBeDisabled();

            await act(async () => {
                pending.resolve(javaAssessments);
            });

            expect(
                getCourseSelector()
            ).toBeEnabled();
        });

        test("displays the mock mode notice", async () => {
            await renderLoadedPage();

            expect(
                screen.getByText(
                    "Preview mode — simulated assessment service"
                )
            ).toBeInTheDocument();
        });
    });

    describe("assessment listing", () => {
        test("renders an AssessmentCard for each assessment", async () => {
            await renderLoadedPage();

            const cards = screen.getAllByRole("article");

            expect(cards).toHaveLength(2);

            for (const card of cards) {
                expect(card).toHaveClass(
                    "m4-assessment-card"
                );
            }
        });

        test("displays published assessment metadata", async () => {
            await renderLoadedPage();

            const card = getAssessmentCard(
                publishedAssessment.title
            );

            expect(
                within(card).getByText("Published")
            ).toBeInTheDocument();

            expect(
                within(card).getByText("70%")
            ).toBeInTheDocument();

            expect(
                within(card).getByText(
                    publishedAssessment.description
                )
            ).toBeInTheDocument();
        });

        test("displays draft assessment metadata", async () => {
            await renderLoadedPage();

            const card = getAssessmentCard(
                draftAssessment.title
            );

            expect(
                within(card).getByText("Draft")
            ).toBeInTheDocument();

            expect(
                within(card).getByText("75%")
            ).toBeInTheDocument();
        });

        test("preserves assessment order", async () => {
            await renderLoadedPage();

            const cards = screen.getAllByRole("article");

            expect(
                within(cards[0]).getByRole("heading")
            ).toHaveTextContent(
                publishedAssessment.title
            );

            expect(
                within(cards[1]).getByRole("heading")
            ).toHaveTextContent(
                draftAssessment.title
            );
        });

        test("does not retrieve details automatically", async () => {
            await renderLoadedPage();

            expect(
                assessmentService.getAssessment
            ).not.toHaveBeenCalled();
        });

        test("renders an empty state when no assessments exist", async () => {
            assessmentService.getCourseAssessments
                .mockResolvedValueOnce([]);

            render(<TrainerAssessmentsPage />);

            expect(
                await screen.findByRole("heading", {
                    name: "No assessments yet.",
                })
            ).toBeInTheDocument();

            expect(
                screen.queryByRole("article")
            ).not.toBeInTheDocument();

            expect(
                screen.queryByRole("alert")
            ).not.toBeInTheDocument();
        });
    });

    describe("course selection", () => {
        test("loads assessments for a newly selected course", async () => {
            await renderLoadedPage();

            assessmentService.getCourseAssessments
                .mockResolvedValueOnce([sqlAssessment]);

            fireEvent.change(getCourseSelector(), {
                target: { value: "102" },
            });

            expect(
                await screen.findByRole("heading", {
                    name: sqlAssessment.title,
                    level: 3,
                })
            ).toBeInTheDocument();

            expect(
                assessmentService.getCourseAssessments
            ).toHaveBeenLastCalledWith(102);
        });

        test("removes assessments belonging to the previous course", async () => {
            await renderLoadedPage();

            assessmentService.getCourseAssessments
                .mockResolvedValueOnce([sqlAssessment]);

            fireEvent.change(getCourseSelector(), {
                target: { value: "102" },
            });

            await screen.findByRole("heading", {
                name: sqlAssessment.title,
            });

            expect(
                screen.queryByRole("heading", {
                    name: publishedAssessment.title,
                })
            ).not.toBeInTheDocument();

            expect(
                screen.queryByRole("heading", {
                    name: draftAssessment.title,
                })
            ).not.toBeInTheDocument();
        });

        test("does not display old assessments while loading a new course", async () => {
            await renderLoadedPage();

            const pending = deferredPromise();

            assessmentService.getCourseAssessments
                .mockReturnValueOnce(pending.promise);

            fireEvent.change(getCourseSelector(), {
                target: { value: "102" },
            });

            expect(
                screen.queryByRole("article")
            ).not.toBeInTheDocument();

            expect(
                screen.getByRole("status", {
                    busy: true,
                })
            ).toBeInTheDocument();

            await act(async () => {
                pending.resolve([sqlAssessment]);
            });
        });

        test("does not request assessments when course selection is cleared", async () => {
            await renderLoadedPage();

            fireEvent.change(getCourseSelector(), {
                target: { value: "" },
            });

            expect(
                await screen.findByRole("heading", {
                    name: "Select a course.",
                })
            ).toBeInTheDocument();

            expect(
                assessmentService.getCourseAssessments
            ).toHaveBeenCalledTimes(1);

            expect(
                screen.queryByRole("article")
            ).not.toBeInTheDocument();
        });

        test("can select another course after clearing the selection", async () => {
            await renderLoadedPage();

            fireEvent.change(getCourseSelector(), {
                target: { value: "" },
            });

            await screen.findByRole("heading", {
                name: "Select a course.",
            });

            assessmentService.getCourseAssessments
                .mockResolvedValueOnce([sqlAssessment]);

            fireEvent.change(getCourseSelector(), {
                target: { value: "102" },
            });

            expect(
                await screen.findByRole("heading", {
                    name: sqlAssessment.title,
                })
            ).toBeInTheDocument();
        });

        test("does not display an empty state while retrieving assessments", async () => {
            const pending = deferredPromise();

            assessmentService.getCourseAssessments
                .mockReturnValueOnce(pending.promise);

            render(<TrainerAssessmentsPage />);

            expect(
                screen.queryByRole("heading", {
                    name: "No assessments yet.",
                })
            ).not.toBeInTheDocument();

            await act(async () => {
                pending.resolve([]);
            });

            expect(
                screen.getByRole("heading", {
                    name: "No assessments yet.",
                })
            ).toBeInTheDocument();
        });
    });

    describe("listing errors and retry", () => {
        test("displays the service error when assessment retrieval fails", async () => {
            assessmentService.getCourseAssessments
                .mockRejectedValueOnce(
                    new Error("Assessment service unavailable.")
                );

            render(<TrainerAssessmentsPage />);

            expect(
                await screen.findByRole("alert")
            ).toHaveTextContent(
                "Assessment service unavailable."
            );
        });

        test.each([
            null,
            undefined,
            {},
            { message: "" },
            { message: "   " },
        ])(
            "displays a fallback for unexpected rejection %p",
            async rejection => {
                assessmentService.getCourseAssessments
                    .mockRejectedValueOnce(rejection);

                render(<TrainerAssessmentsPage />);

                expect(
                    await screen.findByRole("alert")
                ).toHaveTextContent(
                    "Unable to load assessments. Please try again."
                );
            }
        );

        test("does not display an empty state after a retrieval failure", async () => {
            assessmentService.getCourseAssessments
                .mockRejectedValueOnce(
                    new Error("Unable to connect.")
                );

            render(<TrainerAssessmentsPage />);

            await screen.findByRole("alert");

            expect(
                screen.queryByRole("heading", {
                    name: "No assessments yet.",
                })
            ).not.toBeInTheDocument();

            expect(
                screen.getByRole("button", {
                    name: "Try again",
                })
            ).toBeEnabled();
        });

        test("retries assessment retrieval for the selected course", async () => {
            assessmentService.getCourseAssessments
                .mockRejectedValueOnce(
                    new Error("Temporary failure.")
                );

            render(<TrainerAssessmentsPage />);

            await screen.findByRole("alert");

            fireEvent.click(
                screen.getByRole("button", {
                    name: "Try again",
                })
            );

            expect(
                await screen.findByRole("heading", {
                    name: publishedAssessment.title,
                })
            ).toBeInTheDocument();

            expect(
                assessmentService.getCourseAssessments
            ).toHaveBeenCalledTimes(2);

            expect(
                assessmentService.getCourseAssessments
            ).toHaveBeenLastCalledWith(101);

            expect(
                screen.queryByRole("alert")
            ).not.toBeInTheDocument();
        });

        test("displays the latest error when retry fails", async () => {
            assessmentService.getCourseAssessments
                .mockRejectedValueOnce(
                    new Error("First failure.")
                )
                .mockRejectedValueOnce(
                    new Error("Second failure.")
                );

            render(<TrainerAssessmentsPage />);

            await screen.findByRole("alert");

            fireEvent.click(
                screen.getByRole("button", {
                    name: "Try again",
                })
            );

            await waitFor(() => {
                expect(
                    screen.getByRole("alert")
                ).toHaveTextContent("Second failure.");
            });

            expect(
                screen.queryByText("First failure.")
            ).not.toBeInTheDocument();
        });

        test("does not retain previous course assessments after a failed course change", async () => {
            await renderLoadedPage();

            assessmentService.getCourseAssessments
                .mockRejectedValueOnce(
                    new Error("SQL assessments unavailable.")
                );

            fireEvent.change(getCourseSelector(), {
                target: { value: "102" },
            });

            expect(
                await screen.findByRole("alert")
            ).toHaveTextContent(
                "SQL assessments unavailable."
            );

            expect(
                screen.queryByRole("article")
            ).not.toBeInTheDocument();
        });

        test("allows changing courses after a listing failure", async () => {
            assessmentService.getCourseAssessments
                .mockRejectedValueOnce(
                    new Error("Java assessments unavailable.")
                );

            render(<TrainerAssessmentsPage />);

            await screen.findByRole("alert");

            assessmentService.getCourseAssessments
                .mockResolvedValueOnce([sqlAssessment]);

            fireEvent.change(getCourseSelector(), {
                target: { value: "102" },
            });

            expect(
                await screen.findByRole("heading", {
                    name: sqlAssessment.title,
                })
            ).toBeInTheDocument();

            expect(
                screen.queryByRole("alert")
            ).not.toBeInTheDocument();
        });
    });

    describe("assessment detail retrieval", () => {
        test("retrieves the selected assessment by ID", async () => {
            await renderLoadedPage();

            const card = getAssessmentCard(
                publishedAssessment.title
            );

            fireEvent.click(
                within(card).getByRole("button", {
                    name: "View details",
                })
            );

            expect(
                await screen.findByRole("button", {
                    name: "Back to assessments",
                })
            ).toBeInTheDocument();

            expect(
                assessmentService.getAssessment
            ).toHaveBeenCalledWith(1);
        });

        test("retrieves the correct assessment when another card is selected", async () => {
            await renderLoadedPage();

            assessmentService.getAssessment
                .mockResolvedValueOnce({
                    assessment: draftAssessment,
                    questions: [],
                });

            fireEvent.click(
                within(
                    getAssessmentCard(draftAssessment.title)
                ).getByRole("button", {
                    name: "View details",
                })
            );

            await screen.findByRole("button", {
                name: "Back to assessments",
            });

            expect(
                assessmentService.getAssessment
            ).toHaveBeenCalledWith(2);
        });

        test("disables details buttons during detail retrieval", async () => {
            await renderLoadedPage();

            const pending = deferredPromise();

            assessmentService.getAssessment
                .mockReturnValueOnce(pending.promise);

            fireEvent.click(
                within(
                    getAssessmentCard(publishedAssessment.title)
                ).getByRole("button", {
                    name: "View details",
                })
            );

            for (const button of screen.getAllByRole(
                "button",
                { name: "View details" }
            )) {
                expect(button).toBeDisabled();
            }

            expect(getCourseSelector()).toBeDisabled();

            await act(async () => {
                pending.resolve({
                    assessment: publishedAssessment,
                    questions: [],
                });
            });
        });

        test("preserves the assessment list when detail retrieval fails", async () => {
            await renderLoadedPage();

            assessmentService.getAssessment
                .mockRejectedValueOnce(
                    new Error("Assessment details unavailable.")
                );

            fireEvent.click(
                within(
                    getAssessmentCard(publishedAssessment.title)
                ).getByRole("button", {
                    name: "View details",
                })
            );

            expect(
                await screen.findByRole("alert")
            ).toHaveTextContent(
                "Assessment details unavailable."
            );

            expect(
                screen.getAllByRole("article")
            ).toHaveLength(2);
        });

        test("displays a fallback for unexpected detail retrieval errors", async () => {
            await renderLoadedPage();

            assessmentService.getAssessment
                .mockRejectedValueOnce(null);

            fireEvent.click(
                within(
                    getAssessmentCard(publishedAssessment.title)
                ).getByRole("button", {
                    name: "View details",
                })
            );

            expect(
                await screen.findByRole("alert")
            ).toHaveTextContent(
                "Unable to load assessment details. Please try again."
            );
        });

        test("allows retrying detail retrieval after a failure", async () => {
            await renderLoadedPage();

            assessmentService.getAssessment
                .mockRejectedValueOnce(
                    new Error("Temporary failure.")
                );

            const card = getAssessmentCard(
                publishedAssessment.title
            );

            fireEvent.click(
                within(card).getByRole("button", {
                    name: "View details",
                })
            );

            await screen.findByRole("alert");

            const retryButton = within(
                getAssessmentCard(publishedAssessment.title)
            ).getByRole("button", {
                name: "View details",
            });

            expect(retryButton).toBeEnabled();

            fireEvent.click(retryButton);

            expect(
                await screen.findByRole("button", {
                    name: "Back to assessments",
                })
            ).toBeInTheDocument();

            expect(
                screen.queryByRole("alert")
            ).not.toBeInTheDocument();
        });

        test("returns to the assessment list without another retrieval", async () => {
            await renderLoadedPage();

            fireEvent.click(
                within(
                    getAssessmentCard(publishedAssessment.title)
                ).getByRole("button", {
                    name: "View details",
                })
            );

            fireEvent.click(
                await screen.findByRole("button", {
                    name: "Back to assessments",
                })
            );

            expect(
                await screen.findByRole("heading", {
                    name: publishedAssessment.title,
                    level: 3,
                })
            ).toBeInTheDocument();

            expect(
                assessmentService.getCourseAssessments
            ).toHaveBeenCalledTimes(1);
        });
    });

    describe("real API mode", () => {
        beforeEach(() => {
            require("../../../config/apiConfig.js").USE_MOCK_API = false;
            courseDiscoveryApi.getTrainerCourses.mockResolvedValue([{ id: 901, title: "Assigned course" }]);
        });
        test("loads assigned courses and uses real IDs", async () => {
            render(<TrainerAssessmentsPage />);
            await screen.findByRole("option", { name: "Assigned course" });
            await waitFor(() => expect(assessmentService.getCourseAssessments).toHaveBeenCalledWith(901));
            expect(screen.queryByText(/Preview mode/)).not.toBeInTheDocument();
            expect(screen.queryByRole("option", { name: "Java Fundamentals" })).not.toBeInTheDocument();
        });
        test("includes draft courses in the live selector and loads their assessments", async () => {
            const draftId = "21000000-0000-4000-8000-000000000001";
            courseDiscoveryApi.getTrainerCourses.mockResolvedValue([
                { id: 901, title: "Assigned course", status: "PUBLISHED" },
                { id: draftId, title: "Draft course", status: "DRAFT" },
            ]);
            render(<TrainerAssessmentsPage />);
            await screen.findByRole("option", { name: "Draft course" });
            await waitFor(() => expect(assessmentService.getCourseAssessments).toHaveBeenCalledWith(901));

            fireEvent.change(screen.getByLabelText("Course", { exact: true }), {
                target: { value: draftId },
            });
            await waitFor(() => expect(assessmentService.getCourseAssessments).toHaveBeenCalledWith(draftId));
        });

        test("does not list assessments if no assigned courses exist", async () => {
            courseDiscoveryApi.getTrainerCourses.mockResolvedValue([]);
            render(<TrainerAssessmentsPage />);
            await screen.findByText("No assigned courses.");
            expect(assessmentService.getCourseAssessments).not.toHaveBeenCalled();
        });
        test("shows fallback discovery error when no message is returned", async () => {
            courseDiscoveryApi.getTrainerCourses.mockRejectedValueOnce(null);
            render(<TrainerAssessmentsPage />);
            expect(await screen.findByRole("alert")).toHaveTextContent("Unable to load assigned courses. Please try again.");
            expect(assessmentService.getCourseAssessments).not.toHaveBeenCalled();
        });
        test("ignores course discovery completed after unmount", async () => {
            let resolve;
            courseDiscoveryApi.getTrainerCourses.mockReturnValue(new Promise(r => { resolve = r; }));
            const { unmount } = render(<TrainerAssessmentsPage />);
            unmount();
            await act(async () => resolve([{ id: 901, title: "Assigned course" }]));
            expect(assessmentService.getCourseAssessments).not.toHaveBeenCalled();
        });
        test("retries failed course discovery", async () => {
            courseDiscoveryApi.getTrainerCourses.mockRejectedValueOnce(new Error("Discovery unavailable"));
            render(<TrainerAssessmentsPage />);
            expect(await screen.findByRole("alert")).toHaveTextContent("Discovery unavailable");
            fireEvent.click(screen.getByRole("button", { name: "Retry courses" }));
            await screen.findByRole("option", { name: "Assigned course" });
            await waitFor(() => expect(assessmentService.getCourseAssessments).toHaveBeenCalledWith(901));
        });
    });

    describe("assessment creation", () => {
        const creationData = {
            title: "New Java Assessment",
            description: "Evaluate Java knowledge.",
            passingPercentage: 80,
        };

        const createdAssessment = {
            id: 25,
            courseId: 101,
            ...creationData,
            status: "DRAFT",
        };

        function getCreationTitle() {
            return screen.getByRole("textbox", {
                name: "Assessment title",
            });
        }

        function getCreationDescription() {
            return screen.getByRole("textbox", {
                name: "Description",
            });
        }

        function getCreationPercentage() {
            return screen.getByRole("spinbutton", {
                name: "Passing percentage",
            });
        }

        function getCreateButton() {
            return screen.getByRole("button", {
                name: "Create draft",
            });
        }

        function fillCreationForm(data = creationData) {
            fireEvent.change(getCreationTitle(), {
                target: { value: data.title },
            });

            fireEvent.change(getCreationDescription(), {
                target: { value: data.description },
            });

            fireEvent.change(getCreationPercentage(), {
                target: {
                    value: String(data.passingPercentage),
                },
            });
        }

        function submitCreationForm() {
            fireEvent.submit(
                getCreationTitle().closest("form")
            );
        }

        beforeEach(() => {
            assessmentService.createAssessment
                .mockResolvedValue(createdAssessment);

            assessmentService.getAssessment
                .mockResolvedValue({
                    assessment: createdAssessment,
                    questions: [],
                });
        });

        describe("form integration", () => {
            test("renders the reusable AssessmentForm", async () => {
                await renderLoadedPage();

                expect(
                    getCreationTitle().closest("form")
                ).toHaveClass("m4-assessment-form");
            });

            test("initializes the creation form correctly", async () => {
                await renderLoadedPage();

                expect(getCreationTitle()).toHaveValue("");
                expect(getCreationDescription()).toHaveValue("");
                expect(getCreationPercentage()).toHaveValue(70);
            });

            test("does not create an assessment automatically", async () => {
                await renderLoadedPage();

                expect(
                    assessmentService.createAssessment
                ).not.toHaveBeenCalled();
            });

            test("rejects a blank assessment title", async () => {
                await renderLoadedPage();

                submitCreationForm();

                expect(
                    screen.getByText(
                        "Assessment title is required."
                    )
                ).toBeInTheDocument();

                expect(
                    assessmentService.createAssessment
                ).not.toHaveBeenCalled();
            });

            test("rejects an invalid passing percentage", async () => {
                await renderLoadedPage();

                fillCreationForm({
                    ...creationData,
                    passingPercentage: 101,
                });

                submitCreationForm();

                expect(
                    screen.getByText(
                        "Passing percentage must be between 0 and 100."
                    )
                ).toBeInTheDocument();

                expect(
                    assessmentService.createAssessment
                ).not.toHaveBeenCalled();
            });

            test("disables creation while assessments are loading", async () => {
                const pending = deferredPromise();

                assessmentService.getCourseAssessments
                    .mockReturnValueOnce(pending.promise);

                render(<TrainerAssessmentsPage />);

                expect(getCreationTitle()).toBeDisabled();
                expect(getCreationDescription()).toBeDisabled();
                expect(getCreationPercentage()).toBeDisabled();
                expect(getCreateButton()).toBeDisabled();

                await act(async () => {
                    pending.resolve(javaAssessments);
                });

                expect(getCreationTitle()).toBeEnabled();
            });

            test("disables creation when no course is selected", async () => {
                await renderLoadedPage();

                fireEvent.change(getCourseSelector(), {
                    target: { value: "" },
                });

                await screen.findByRole("heading", {
                    name: "Select a course.",
                });

                expect(getCreationTitle()).toBeDisabled();
                expect(getCreationDescription()).toBeDisabled();
                expect(getCreationPercentage()).toBeDisabled();
                expect(getCreateButton()).toBeDisabled();

                submitCreationForm();

                expect(
                    assessmentService.createAssessment
                ).not.toHaveBeenCalled();
            });

            test("disables creation after a listing failure", async () => {
                assessmentService.getCourseAssessments
                    .mockRejectedValueOnce(
                        new Error("Course assessments unavailable.")
                    );

                render(<TrainerAssessmentsPage />);

                await screen.findByRole("alert");

                expect(getCreationTitle()).toBeDisabled();
                expect(getCreateButton()).toBeDisabled();

                submitCreationForm();

                expect(
                    assessmentService.createAssessment
                ).not.toHaveBeenCalled();
            });

            test("enables creation after successful listing retry", async () => {
                assessmentService.getCourseAssessments
                    .mockRejectedValueOnce(
                        new Error("Temporary failure.")
                    );

                render(<TrainerAssessmentsPage />);

                await screen.findByRole("alert");

                fireEvent.click(
                    screen.getByRole("button", {
                        name: "Try again",
                    })
                );

                await screen.findByRole("heading", {
                    name: publishedAssessment.title,
                });

                expect(getCreationTitle()).toBeEnabled();
                expect(getCreateButton()).toBeEnabled();
            });
        });

        describe("successful creation", () => {
            test("submits the correct course ID and assessment data", async () => {
                await renderLoadedPage();

                fillCreationForm();
                fireEvent.click(getCreateButton());

                await screen.findByRole("button", {
                    name: "Back to assessments",
                });

                expect(
                    assessmentService.createAssessment
                ).toHaveBeenCalledTimes(1);

                expect(
                    assessmentService.createAssessment
                ).toHaveBeenCalledWith(
                    101,
                    creationData
                );
            });

            test("uses the newly selected course ID", async () => {
                await renderLoadedPage();

                assessmentService.getCourseAssessments
                    .mockResolvedValueOnce([sqlAssessment]);

                fireEvent.change(getCourseSelector(), {
                    target: { value: "102" },
                });

                await screen.findByRole("heading", {
                    name: sqlAssessment.title,
                });

                const sqlDraft = {
                    ...createdAssessment,
                    courseId: 102,
                };

                assessmentService.createAssessment
                    .mockResolvedValueOnce(sqlDraft);

                assessmentService.getAssessment
                    .mockResolvedValueOnce({
                        assessment: sqlDraft,
                        questions: [],
                    });

                fillCreationForm();
                submitCreationForm();

                await screen.findByRole("button", {
                    name: "Back to assessments",
                });

                expect(
                    assessmentService.createAssessment
                ).toHaveBeenCalledWith(
                    102,
                    creationData
                );
            });

            test("submits trimmed metadata", async () => {
                await renderLoadedPage();

                fillCreationForm({
                    title: "  New Java Assessment  ",
                    description: "  Evaluate Java knowledge.  ",
                    passingPercentage: 80,
                });

                submitCreationForm();

                await screen.findByRole("button", {
                    name: "Back to assessments",
                });

                expect(
                    assessmentService.createAssessment
                ).toHaveBeenCalledWith(
                    101,
                    creationData
                );
            });

            test.each([0, 75, 100])(
                "submits a valid passing percentage of %p",
                async passingPercentage => {
                    await renderLoadedPage();

                    fillCreationForm({
                        ...creationData,
                        passingPercentage,
                    });

                    submitCreationForm();

                    await screen.findByRole("button", {
                        name: "Back to assessments",
                    });

                    expect(
                        assessmentService.createAssessment
                    ).toHaveBeenCalledWith(101, {
                        ...creationData,
                        passingPercentage,
                    });
                }
            );

            test("rejects fractional percentages before creating a draft", async () => {
                await renderLoadedPage();
                fillCreationForm({ ...creationData, passingPercentage: 75.5 });
                submitCreationForm();
                expect(screen.getByText("Passing percentage must be a whole number.")).toBeInTheDocument();
                expect(assessmentService.createAssessment).not.toHaveBeenCalled();
            });

            test("retrieves details using the newly created assessment ID", async () => {
                await renderLoadedPage();

                fillCreationForm();
                submitCreationForm();

                await screen.findByRole("button", {
                    name: "Back to assessments",
                });

                expect(
                    assessmentService.getAssessment
                ).toHaveBeenCalledWith(25);
            });

            test("opens the newly created draft", async () => {
                await renderLoadedPage();

                fillCreationForm();
                submitCreationForm();

                expect(
                    await screen.findByRole("heading", {
                        name: createdAssessment.title,
                        level: 2,
                    })
                ).toBeInTheDocument();

                expect(
                    screen.getByText("Draft", {
                        exact: true,
                    })
                ).toBeInTheDocument();
            });

            test("displays successful creation feedback", async () => {
                await renderLoadedPage();

                fillCreationForm();
                submitCreationForm();

                expect(
                    await screen.findByText(
                        "Assessment draft created successfully."
                    )
                ).toBeInTheDocument();
            });

            test("adds the created assessment to the existing list", async () => {
                await renderLoadedPage();

                fillCreationForm();
                submitCreationForm();

                fireEvent.click(
                    await screen.findByRole("button", {
                        name: "Back to assessments",
                    })
                );

                expect(
                    await screen.findByRole("heading", {
                        name: createdAssessment.title,
                        level: 3,
                    })
                ).toBeInTheDocument();

                expect(
                    screen.getAllByRole("article")
                ).toHaveLength(3);
            });

            test("does not require another list request after creation", async () => {
                await renderLoadedPage();

                fillCreationForm();
                submitCreationForm();

                await screen.findByRole("button", {
                    name: "Back to assessments",
                });

                expect(
                    assessmentService.getCourseAssessments
                ).toHaveBeenCalledTimes(1);
            });

            test("resets the creation form after successful creation", async () => {
                await renderLoadedPage();

                fillCreationForm();
                submitCreationForm();

                fireEvent.click(
                    await screen.findByRole("button", {
                        name: "Back to assessments",
                    })
                );

                expect(getCreationTitle()).toHaveValue("");
                expect(getCreationDescription()).toHaveValue("");
                expect(getCreationPercentage()).toHaveValue(70);
            });
        });

        describe("pending creation", () => {
            test("disables the form while creation is pending", async () => {
                await renderLoadedPage();

                const pending = deferredPromise();

                assessmentService.createAssessment
                    .mockReturnValueOnce(pending.promise);

                fillCreationForm();
                submitCreationForm();

                expect(getCreationTitle()).toBeDisabled();
                expect(getCreationDescription()).toBeDisabled();
                expect(getCreationPercentage()).toBeDisabled();

                expect(
                    screen.getByRole("button", {
                        name: "Saving...",
                    })
                ).toBeDisabled();

                await act(async () => {
                    pending.resolve(createdAssessment);
                });
            });

            test("disables course selection and detail retrieval while saving", async () => {
                await renderLoadedPage();

                const pending = deferredPromise();

                assessmentService.createAssessment
                    .mockReturnValueOnce(pending.promise);

                fillCreationForm();
                submitCreationForm();

                expect(getCourseSelector()).toBeDisabled();

                for (const button of screen.getAllByRole(
                    "button",
                    { name: "View details" }
                )) {
                    expect(button).toBeDisabled();
                }

                await act(async () => {
                    pending.resolve(createdAssessment);
                });
            });

            test("prevents duplicate submissions while saving", async () => {
                await renderLoadedPage();

                const pending = deferredPromise();

                assessmentService.createAssessment
                    .mockReturnValueOnce(pending.promise);

                fillCreationForm();

                submitCreationForm();
                submitCreationForm();
                submitCreationForm();

                expect(
                    assessmentService.createAssessment
                ).toHaveBeenCalledTimes(1);

                await act(async () => {
                    pending.resolve(createdAssessment);
                });
            });

            test("does not retrieve details before creation completes", async () => {
                await renderLoadedPage();

                const pending = deferredPromise();

                assessmentService.createAssessment
                    .mockReturnValueOnce(pending.promise);

                fillCreationForm();
                submitCreationForm();

                expect(
                    assessmentService.getAssessment
                ).not.toHaveBeenCalled();

                await act(async () => {
                    pending.resolve(createdAssessment);
                });

                expect(
                    assessmentService.getAssessment
                ).toHaveBeenCalledWith(25);
            });
        });

        describe("creation failures", () => {
            test("displays the service error when creation fails", async () => {
                await renderLoadedPage();

                assessmentService.createAssessment
                    .mockRejectedValueOnce(
                        new Error("Assessment creation failed.")
                    );

                fillCreationForm();
                submitCreationForm();

                expect(
                    await screen.findByRole("alert")
                ).toHaveTextContent(
                    "Assessment creation failed."
                );
            });

            test.each([
                null,
                undefined,
                {},
                { message: "" },
                { message: "   " },
            ])(
                "displays fallback feedback for rejection %p",
                async rejection => {
                    await renderLoadedPage();

                    assessmentService.createAssessment
                        .mockRejectedValueOnce(rejection);

                    fillCreationForm();
                    submitCreationForm();

                    expect(
                        await screen.findByRole("alert")
                    ).toHaveTextContent(
                        "Unable to create assessment. Please try again."
                    );
                }
            );

            test("preserves entered values after creation fails", async () => {
                await renderLoadedPage();

                assessmentService.createAssessment
                    .mockRejectedValueOnce(
                        new Error("Creation failed.")
                    );

                fillCreationForm();
                submitCreationForm();

                await screen.findByRole("alert");

                expect(getCreationTitle()).toHaveValue(
                    creationData.title
                );

                expect(getCreationDescription()).toHaveValue(
                    creationData.description
                );

                expect(getCreationPercentage()).toHaveValue(
                    creationData.passingPercentage
                );
            });

            test("restores controls after creation fails", async () => {
                await renderLoadedPage();

                assessmentService.createAssessment
                    .mockRejectedValueOnce(
                        new Error("Creation failed.")
                    );

                fillCreationForm();
                submitCreationForm();

                await screen.findByRole("alert");

                expect(getCreationTitle()).toBeEnabled();
                expect(getCreationDescription()).toBeEnabled();
                expect(getCreationPercentage()).toBeEnabled();
                expect(getCreateButton()).toBeEnabled();
                expect(getCourseSelector()).toBeEnabled();
            });

            test("preserves the existing list after creation fails", async () => {
                await renderLoadedPage();

                assessmentService.createAssessment
                    .mockRejectedValueOnce(
                        new Error("Creation failed.")
                    );

                fillCreationForm();
                submitCreationForm();

                await screen.findByRole("alert");

                expect(
                    screen.getAllByRole("article")
                ).toHaveLength(2);

                expect(
                    assessmentService.getAssessment
                ).not.toHaveBeenCalled();

                expect(
                    assessmentService.getCourseAssessments
                ).toHaveBeenCalledTimes(1);
            });

            test("allows retrying a failed creation request", async () => {
                await renderLoadedPage();

                assessmentService.createAssessment
                    .mockRejectedValueOnce(
                        new Error("Temporary failure.")
                    );

                fillCreationForm();
                submitCreationForm();

                await screen.findByRole("alert");

                submitCreationForm();

                await screen.findByRole("button", {
                    name: "Back to assessments",
                });

                expect(
                    assessmentService.createAssessment
                ).toHaveBeenCalledTimes(2);

                expect(
                    screen.queryByRole("alert")
                ).not.toBeInTheDocument();
            });
        });

        describe("partial creation failures", () => {
            async function createWithDetailFailure() {
                await renderLoadedPage();

                assessmentService.getAssessment
                    .mockRejectedValueOnce(
                        new Error("Details unavailable.")
                    );

                fillCreationForm();
                submitCreationForm();

                await screen.findByRole("alert");
            }

            test("distinguishes successful creation from failed detail retrieval", async () => {
                await createWithDetailFailure();

                expect(
                    screen.getByRole("alert")
                ).toHaveTextContent(
                    "Assessment draft created, but its details could not be loaded."
                );

                expect(
                    screen.getByText(
                        "Assessment draft created successfully."
                    )
                ).toBeInTheDocument();
            });

            test("retains the created assessment in the list", async () => {
                await createWithDetailFailure();

                expect(
                    screen.getByRole("heading", {
                        name: createdAssessment.title,
                        level: 3,
                    })
                ).toBeInTheDocument();

                expect(
                    screen.getAllByRole("article")
                ).toHaveLength(3);
            });

            test("resets the form because creation succeeded", async () => {
                await createWithDetailFailure();

                expect(getCreationTitle()).toHaveValue("");
                expect(getCreationDescription()).toHaveValue("");
                expect(getCreationPercentage()).toHaveValue(70);
            });

            test("allows retrieving the created draft without creating it again", async () => {
                await createWithDetailFailure();

                const card = getAssessmentCard(
                    createdAssessment.title
                );

                fireEvent.click(
                    within(card).getByRole("button", {
                        name: "View details",
                    })
                );

                await screen.findByRole("button", {
                    name: "Back to assessments",
                });

                expect(
                    assessmentService.createAssessment
                ).toHaveBeenCalledTimes(1);

                expect(
                    assessmentService.getAssessment
                ).toHaveBeenCalledTimes(2);

                expect(
                    assessmentService.getAssessment
                ).toHaveBeenLastCalledWith(25);
            });
        });
    });
});