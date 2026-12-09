jest.mock("../../identity/services/session.js", () => ({
    loadSession: jest.fn()
}));

describe("assessmentMock — lifecycle", () => {
    let assessmentMock;
    let loadSession;
    let enrollmentMock;

    const trainerId = 2;
    const courseId = 101;

    const assessmentData = {
        title: "Practice Assessment",
        description: "A practice assessment for learners.",
        passingPercentage: 75
    };

    beforeEach(() => {
        jest.resetModules();

        ({ loadSession } = require(
            "../../identity/services/session.js"
        ));

        ({ assessmentMock } = require(
            "../mocks/assessmentMock.js"
        ));

        ({ enrollmentMock } = require(
            "../mocks/enrollmentMock.js"
        ));

        loadSession.mockReturnValue({
            user: {
                id: trainerId,
                roles: ["TRAINER"]
            }
        });
    });

    describe("assessment lifecycle", () => {
        async function createValidDraft(points = 10) {
            const assessment =
                await assessmentMock.createAssessment(
                    courseId,
                    assessmentData
                );

            const question =
                await assessmentMock.addQuestion(
                    assessment.id,
                    {
                        questionText: "What is encapsulation?",
                        points,
                        displayOrder: 1
                    }
                );

            await assessmentMock.addOption(question.id, {
                optionText: "Bundling data and behavior",
                correct: true,
                displayOrder: 1
            });

            await assessmentMock.addOption(question.id, {
                optionText: "Compiling source code",
                correct: false,
                displayOrder: 2
            });

            return assessment;
        }

        test("publishes a valid draft assessment", async () => {
            const draft = await createValidDraft();

            const published =
                await assessmentMock.publishAssessment(draft.id);

            expect(published).toEqual({
                ...draft,
                status: "PUBLISHED"
            });

            const detail =
                await assessmentMock.getAssessment(draft.id);

            expect(detail.assessment.status).toBe("PUBLISHED");
        });

        test("closes a published assessment", async () => {
            const draft = await createValidDraft();

            const published =
                await assessmentMock.publishAssessment(draft.id);

            const closed =
                await assessmentMock.closeAssessment(draft.id);

            expect(closed).toEqual({
                ...published,
                status: "CLOSED"
            });

            const detail =
                await assessmentMock.getAssessment(draft.id);

            expect(detail.assessment.status).toBe("CLOSED");
        });

        test.each([
            "publishAssessment",
            "closeAssessment"
        ])("rejects %s for a nonexistent assessment", async method => {
            await expect(
                assessmentMock[method](999)
            ).rejects.toThrow("Assessment not found.");
        });

        test.each([
            "publishAssessment",
            "closeAssessment"
        ])("rejects %s for a deleted assessment", async method => {
            const draft = await createValidDraft();

            await assessmentMock.deleteAssessment(draft.id);

            await expect(
                assessmentMock[method](draft.id)
            ).rejects.toThrow("Assessment not found.");
        });

        test.each(["PUBLISHED", "CLOSED"])(
            "rejects publication of a %s assessment",
            async status => {
                if (status === "CLOSED") {
                    await assessmentMock.closeAssessment(1);
                }

                await expect(
                    assessmentMock.publishAssessment(1)
                ).rejects.toThrow(
                    "Only draft assessments can be published."
                );

                const detail =
                    await assessmentMock.getAssessment(1);

                expect(detail.assessment.status).toBe(status);
            }
        );

        test.each(["DRAFT", "CLOSED"])(
            "rejects closure of a %s assessment",
            async status => {
                let assessmentId;

                if (status === "DRAFT") {
                    const draft = await createValidDraft();
                    assessmentId = draft.id;
                } else {
                    await assessmentMock.closeAssessment(1);
                    assessmentId = 1;
                }

                await expect(
                    assessmentMock.closeAssessment(assessmentId)
                ).rejects.toThrow(
                    "Only published assessments can be closed."
                );

                const detail =
                    await assessmentMock.getAssessment(assessmentId);

                expect(detail.assessment.status).toBe(status);
            }
        );

        test.each([
            ["publishAssessment", ["LEARNER"]],
            ["publishAssessment", ["ADMIN"]],
            ["publishAssessment", null],
            ["closeAssessment", ["LEARNER"]],
            ["closeAssessment", ["ADMIN"]],
            ["closeAssessment", null]
        ])("rejects unauthorized %s with roles %j", async (
            method,
            roles
        ) => {
            const draft = await createValidDraft();

            const assessmentId =
                method === "publishAssessment" ? draft.id : 1;

            loadSession.mockReturnValue(
                roles === null
                    ? null
                    : { user: { id: 3, roles } }
            );

            await expect(
                assessmentMock[method](assessmentId)
            ).rejects.toThrow("Trainer access required.");
        });

        test("allows lifecycle transitions for a multi-role trainer", async () => {
            const draft = await createValidDraft();

            loadSession.mockReturnValue({
                user: {
                    id: trainerId,
                    roles: ["LEARNER", "TRAINER"]
                }
            });

            const published =
                await assessmentMock.publishAssessment(draft.id);

            expect(published.status).toBe("PUBLISHED");

            const closed =
                await assessmentMock.closeAssessment(draft.id);

            expect(closed.status).toBe("CLOSED");
        });

        test("rejects publication of an empty assessment", async () => {
            const draft =
                await assessmentMock.createAssessment(
                    courseId,
                    assessmentData
                );

            await expect(
                assessmentMock.publishAssessment(draft.id)
            ).rejects.toThrow(
                "Add at least one question before publishing."
            );
        });

        test("rejects publication when a question has no correct option", async () => {
            const draft = await createValidDraft();

            const [question] =
                await assessmentMock.getQuestions(draft.id);

            const options =
                await assessmentMock.getOptions(question.id);

            const correct = options.find(option => option.correct);

            await assessmentMock.updateOption(correct.id, {
                ...correct,
                correct: false
            });

            await expect(
                assessmentMock.publishAssessment(draft.id)
            ).rejects.toThrow(
                "Every question needs at least two options and a correct answer."
            );
        });

        test("returns a defensive copy after publication", async () => {
            const draft = await createValidDraft();

            const published =
                await assessmentMock.publishAssessment(draft.id);

            published.status = "DRAFT";
            published.title = "Modified externally";

            const detail =
                await assessmentMock.getAssessment(draft.id);

            expect(detail.assessment.status).toBe("PUBLISHED");
            expect(detail.assessment.title).toBe(draft.title);
        });

        test("returns a defensive copy after closure", async () => {
            const closed =
                await assessmentMock.closeAssessment(1);

            closed.status = "PUBLISHED";

            const detail =
                await assessmentMock.getAssessment(1);

            expect(detail.assessment.status).toBe("CLOSED");
        });

        test("allows publication at the maximum supported total points", async () => {
            const draft = await createValidDraft(2147483647);

            const published =
                await assessmentMock.publishAssessment(draft.id);

            expect(published.status).toBe("PUBLISHED");
        });

        test("rejects publication when total points exceed the supported maximum", async () => {
            const draft = await createValidDraft(2147483647);

            const question =
                await assessmentMock.addQuestion(draft.id, {
                    questionText: "Additional question",
                    points: 1,
                    displayOrder: 2
                });

            await assessmentMock.addOption(question.id, {
                optionText: "Correct answer",
                correct: true,
                displayOrder: 1
            });

            await assessmentMock.addOption(question.id, {
                optionText: "Incorrect answer",
                correct: false,
                displayOrder: 2
            });

            await expect(
                assessmentMock.publishAssessment(draft.id)
            ).rejects.toThrow(
                "Assessment total points exceed the supported maximum."
            );

            const detail =
                await assessmentMock.getAssessment(draft.id);

            expect(detail.assessment.status).toBe("DRAFT");
        });

        test("excludes deleted questions from the total points limit", async () => {
            const draft = await createValidDraft(2147483647);

            const deletedQuestion =
                await assessmentMock.addQuestion(draft.id, {
                    questionText: "Deleted question",
                    points: 10,
                    displayOrder: 2
                });

            await assessmentMock.deleteQuestion(
                deletedQuestion.id
            );

            const published =
                await assessmentMock.publishAssessment(draft.id);

            expect(published.status).toBe("PUBLISHED");
        });
    });

});
