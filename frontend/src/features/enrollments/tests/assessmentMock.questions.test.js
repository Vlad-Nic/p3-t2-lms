jest.mock("../../identity/services/session.js", () => ({
    loadSession: jest.fn()
}));

describe("assessmentMock — questions", () => {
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

    describe("question management", () => {
        const questionData = {
            questionText: "What is encapsulation?",
            points: 10,
            displayOrder: 1
        };

        async function createDraftAssessment() {
            return assessmentMock.createAssessment(
                courseId,
                assessmentData
            );
        }

        test("creates a question with the expected response structure", async () => {
            const assessment = await createDraftAssessment();

            const question = await assessmentMock.addQuestion(
                assessment.id,
                questionData
            );

            expect(question).toEqual({
                id: 6,
                assessmentId: assessment.id,
                questionText: questionData.questionText,
                points: 10,
                displayOrder: 1
            });
        });

        test("persists a newly created question in assessment details", async () => {
            const assessment = await createDraftAssessment();

            const question = await assessmentMock.addQuestion(
                assessment.id,
                questionData
            );

            const details = await assessmentMock.getAssessment(
                assessment.id
            );

            expect(details.questions).toHaveLength(1);

            expect(details.questions[0]).toMatchObject({
                id: question.id,
                questionText: questionData.questionText,
                points: 10,
                displayOrder: 1,
                options: []
            });
        });

        test("generates unique IDs for newly created questions", async () => {
            const assessment = await createDraftAssessment();

            const first = await assessmentMock.addQuestion(
                assessment.id,
                questionData
            );

            const second = await assessmentMock.addQuestion(
                assessment.id,
                {
                    ...questionData,
                    displayOrder: 2
                }
            );

            expect(first.id).toBe(6);
            expect(second.id).toBe(7);
        });

        test("isolates questions belonging to different assessments", async () => {
            const first = await createDraftAssessment();
            const second = await createDraftAssessment();

            await assessmentMock.addQuestion(
                first.id,
                questionData
            );

            const firstDetails = await assessmentMock.getAssessment(
                first.id
            );

            const secondDetails = await assessmentMock.getAssessment(
                second.id
            );

            expect(firstDetails.questions).toHaveLength(1);
            expect(secondDetails.questions).toEqual([]);
        });

        test("rejects question creation for a nonexistent assessment", async () => {
            await expect(
                assessmentMock.addQuestion(999, questionData)
            ).rejects.toThrow("Assessment not found.");
        });

        test("rejects question creation for a deleted assessment", async () => {
            const assessment = await createDraftAssessment();

            await assessmentMock.deleteAssessment(assessment.id);

            await expect(
                assessmentMock.addQuestion(
                    assessment.id,
                    questionData
                )
            ).rejects.toThrow("Assessment not found.");
        });

        test("rejects question creation for a published assessment", async () => {
            await expect(
                assessmentMock.addQuestion(1, questionData)
            ).rejects.toThrow(
                "Only draft assessments can be modified."
            );
        });

        test("rejects question creation for a closed assessment", async () => {
            await assessmentMock.closeAssessment(1);

            await expect(
                assessmentMock.addQuestion(1, questionData)
            ).rejects.toThrow(
                "Only draft assessments can be modified."
            );
        });

        test.each([
            { user: { id: 1, roles: ["LEARNER"] } },
            { user: { id: 3, roles: ["ADMIN"] } },
            null
        ])("rejects unauthorized question creation: %j", async (session) => {
            const assessment = await createDraftAssessment();

            loadSession.mockReturnValue(session);

            await expect(
                assessmentMock.addQuestion(
                    assessment.id,
                    questionData
                )
            ).rejects.toThrow("Trainer access required.");
        });

        test.each([
            "",
            "   ",
            null,
            undefined,
            123
        ])("rejects invalid question text: %s", async (invalidText) => {
            const assessment = await createDraftAssessment();

            await expect(
                assessmentMock.addQuestion(assessment.id, {
                    ...questionData,
                    questionText: invalidText
                })
            ).rejects.toThrow("Question text is required.");
        });

        test("trims leading and trailing whitespace from question text", async () => {
            const assessment = await createDraftAssessment();

            const question = await assessmentMock.addQuestion(
                assessment.id,
                {
                    ...questionData,
                    questionText: "   What is encapsulation?   "
                }
            );

            expect(question.questionText).toBe(
                "What is encapsulation?"
            );
        });

        test.each([
            null,
            undefined
        ])("rejects missing question points: %s", async (points) => {
            const assessment = await createDraftAssessment();

            await expect(
                assessmentMock.addQuestion(assessment.id, {
                    ...questionData,
                    points
                })
            ).rejects.toThrow("Question points are required.");
        });

        test.each([
            0,
            -1,
            1.5,
            NaN,
            Infinity,
            "10"
        ])("rejects invalid question points: %s", async (points) => {
            const assessment = await createDraftAssessment();

            await expect(
                assessmentMock.addQuestion(assessment.id, {
                    ...questionData,
                    points
                })
            ).rejects.toThrow(
                "Question points must be greater than zero."
            );
        });

        test.each([
            null,
            undefined
        ])("rejects missing display order: %s", async (displayOrder) => {
            const assessment = await createDraftAssessment();

            await expect(
                assessmentMock.addQuestion(assessment.id, {
                    ...questionData,
                    displayOrder
                })
            ).rejects.toThrow("Display order is required.");
        });

        test.each([
            0,
            -1,
            1.5,
            NaN,
            Infinity,
            "1"
        ])("rejects invalid display order: %s", async (displayOrder) => {
            const assessment = await createDraftAssessment();

            await expect(
                assessmentMock.addQuestion(assessment.id, {
                    ...questionData,
                    displayOrder
                })
            ).rejects.toThrow(
                "Display order must be greater than zero."
            );
        });

        test("does not persist a question when validation fails", async () => {
            const assessment = await createDraftAssessment();

            await expect(
                assessmentMock.addQuestion(assessment.id, {
                    ...questionData,
                    points: 0
                })
            ).rejects.toThrow();

            const details = await assessmentMock.getAssessment(
                assessment.id
            );

            expect(details.questions).toEqual([]);
        });

        test("does not consume a question ID when validation fails", async () => {
            const assessment = await createDraftAssessment();

            await expect(
                assessmentMock.addQuestion(assessment.id, {
                    ...questionData,
                    questionText: ""
                })
            ).rejects.toThrow();

            const question = await assessmentMock.addQuestion(
                assessment.id,
                questionData
            );

            expect(question.id).toBe(6);
        });

        test("returns a defensive question creation response", async () => {
            const assessment = await createDraftAssessment();

            const question = await assessmentMock.addQuestion(
                assessment.id,
                questionData
            );

            question.questionText = "Unauthorized Change";
            question.points = 999;

            const details = await assessmentMock.getAssessment(
                assessment.id
            );

            expect(details.questions[0].questionText).toBe(
                questionData.questionText
            );

            expect(details.questions[0].points).toBe(10);
        });

        test("retrieves standalone question responses for an assessment", async () => {
            const assessment = await createDraftAssessment();

            const created = await assessmentMock.addQuestion(
                assessment.id,
                questionData
            );

            const questions = await assessmentMock.getQuestions(
                assessment.id
            );

            expect(questions).toEqual([
                {
                    id: created.id,
                    assessmentId: assessment.id,
                    questionText: questionData.questionText,
                    points: 10,
                    displayOrder: 1
                }
            ]);
        });

        test("returns an empty question list for a new assessment", async () => {
            const assessment = await createDraftAssessment();

            await expect(
                assessmentMock.getQuestions(assessment.id)
            ).resolves.toEqual([]);
        });

        test("retrieves questions from a published assessment", async () => {
            const questions = await assessmentMock.getQuestions(1);

            expect(questions).toHaveLength(5);

            expect(questions[0]).toMatchObject({
                id: 1,
                assessmentId: 1,
                points: 10,
                displayOrder: 1
            });
        });

        test("retrieves questions from a closed assessment", async () => {
            await assessmentMock.closeAssessment(1);

            const questions = await assessmentMock.getQuestions(1);

            expect(questions).toHaveLength(5);
        });

        test("excludes questions belonging to other assessments", async () => {
            const first = await createDraftAssessment();
            const second = await createDraftAssessment();

            const firstQuestion = await assessmentMock.addQuestion(
                first.id,
                questionData
            );

            await assessmentMock.addQuestion(
                second.id,
                {
                    ...questionData,
                    questionText: "What is inheritance?"
                }
            );

            const questions = await assessmentMock.getQuestions(
                first.id
            );

            expect(questions).toEqual([firstQuestion]);
        });

        test("sorts questions by ascending display order", async () => {
            const assessment = await createDraftAssessment();

            for (const displayOrder of [3, 1, 2]) {
                await assessmentMock.addQuestion(
                    assessment.id,
                    {
                        ...questionData,
                        displayOrder
                    }
                );
            }

            const questions = await assessmentMock.getQuestions(
                assessment.id
            );

            expect(
                questions.map(question => question.displayOrder)
            ).toEqual([1, 2, 3]);
        });

        test("sorts questions with identical display orders by ID", async () => {
            const assessment = await createDraftAssessment();

            const first = await assessmentMock.addQuestion(
                assessment.id,
                questionData
            );

            const second = await assessmentMock.addQuestion(
                assessment.id,
                questionData
            );

            const questions = await assessmentMock.getQuestions(
                assessment.id
            );

            expect(
                questions.map(question => question.id)
            ).toEqual([first.id, second.id]);
        });

        test("rejects question retrieval for a nonexistent assessment", async () => {
            await expect(
                assessmentMock.getQuestions(999)
            ).rejects.toThrow("Assessment not found.");
        });

        test("rejects question retrieval for a deleted assessment", async () => {
            const assessment = await createDraftAssessment();

            await assessmentMock.addQuestion(
                assessment.id,
                questionData
            );

            await assessmentMock.deleteAssessment(
                assessment.id
            );

            await expect(
                assessmentMock.getQuestions(assessment.id)
            ).rejects.toThrow("Assessment not found.");
        });

        test.each([
            { user: { id: 1, roles: ["LEARNER"] } },
            { user: { id: 3, roles: ["ADMIN"] } },
            null
        ])("rejects unauthorized question retrieval: %j", async (session) => {
            loadSession.mockReturnValue(session);

            await expect(
                assessmentMock.getQuestions(1)
            ).rejects.toThrow("Trainer access required.");
        });

        test("allows question retrieval by a user with multiple roles including trainer", async () => {
            loadSession.mockReturnValue({
                user: {
                    id: trainerId,
                    roles: ["LEARNER", "TRAINER"]
                }
            });

            const questions = await assessmentMock.getQuestions(1);

            expect(questions).toHaveLength(5);
        });

        test("returns defensive copies of standalone question responses", async () => {
            const assessment = await createDraftAssessment();

            await assessmentMock.addQuestion(
                assessment.id,
                questionData
            );

            const questions = await assessmentMock.getQuestions(
                assessment.id
            );

            questions[0].questionText = "Unauthorized Change";
            questions[0].points = 999;
            questions[0].displayOrder = 99;

            const retrieved = await assessmentMock.getQuestions(
                assessment.id
            );

            expect(retrieved[0]).toMatchObject({
                questionText: questionData.questionText,
                points: 10,
                displayOrder: 1
            });
        });

        test("returns an independent question array", async () => {
            const questions = await assessmentMock.getQuestions(1);

            questions.length = 0;

            const retrieved = await assessmentMock.getQuestions(1);

            expect(retrieved).toHaveLength(5);
        });

        test("excludes answer options from standalone question responses", async () => {
            const questions = await assessmentMock.getQuestions(1);

            for (const question of questions) {
                expect(question).not.toHaveProperty("options");
                expect(question).not.toHaveProperty("correct");
            }
        });

        test("updates the editable fields of a draft question", async () => {
            const assessment = await createDraftAssessment();

            const created = await assessmentMock.addQuestion(
                assessment.id,
                questionData
            );

            const updatedData = {
                questionText: "What is inheritance?",
                points: 20,
                displayOrder: 2
            };

            const updated = await assessmentMock.updateQuestion(
                created.id,
                updatedData
            );

            expect(updated).toEqual({
                id: created.id,
                assessmentId: assessment.id,
                ...updatedData
            });

            const questions = await assessmentMock.getQuestions(
                assessment.id
            );

            expect(questions).toEqual([updated]);
        });

        test("preserves immutable question fields during an update", async () => {
            const assessment = await createDraftAssessment();

            const created = await assessmentMock.addQuestion(
                assessment.id,
                questionData
            );

            const updated = await assessmentMock.updateQuestion(
                created.id,
                {
                    ...questionData,
                    questionText: "Updated Question",
                    id: 999,
                    assessmentId: 999
                }
            );

            expect(updated.id).toBe(created.id);
            expect(updated.assessmentId).toBe(assessment.id);
            expect(updated.questionText).toBe("Updated Question");
        });

        test("preserves existing options and correct answers when updating a question", async () => {
            const assessment = await createDraftAssessment();

            const question = await assessmentMock.addQuestion(
                assessment.id,
                questionData
            );

            await assessmentMock.addOption(
                question.id,
                {
                    optionText: "Bundling data and behavior",
                    correct: true,
                    displayOrder: 1
                }
            );

            await assessmentMock.addOption(
                question.id,
                {
                    optionText: "Creating a loop",
                    correct: false,
                    displayOrder: 2
                }
            );

            const before = await assessmentMock.getAssessment(
                assessment.id
            );

            expect(before.questions[0].options).toHaveLength(2);

            await assessmentMock.updateQuestion(question.id, {
                ...questionData,
                points: 20,
                options: []
            });

            const after = await assessmentMock.getAssessment(
                assessment.id
            );

            expect(after.questions[0].options).toEqual(
                before.questions[0].options
            );

            expect(after.questions[0].points).toBe(20);

            expect(
                after.questions[0].options.filter(
                    option => option.correct
                )
            ).toHaveLength(1);
        });

        test("preserves unrelated questions when updating a question", async () => {
            const firstAssessment = await createDraftAssessment();
            const secondAssessment = await createDraftAssessment();

            const first = await assessmentMock.addQuestion(
                firstAssessment.id,
                questionData
            );

            const second = await assessmentMock.addQuestion(
                firstAssessment.id,
                {
                    ...questionData,
                    displayOrder: 2
                }
            );

            const third = await assessmentMock.addQuestion(
                secondAssessment.id,
                questionData
            );

            const updated = await assessmentMock.updateQuestion(
                first.id,
                {
                    ...questionData,
                    points: 50
                }
            );

            expect(
                await assessmentMock.getQuestions(firstAssessment.id)
            ).toEqual([updated, second]);

            expect(
                await assessmentMock.getQuestions(secondAssessment.id)
            ).toEqual([third]);
        });

        test("rejects updates to a nonexistent question", async () => {
            await expect(
                assessmentMock.updateQuestion(999, questionData)
            ).rejects.toThrow("Question not found.");
        });

        test("rejects updates to questions belonging to deleted assessments", async () => {
            const assessment = await createDraftAssessment();

            const question = await assessmentMock.addQuestion(
                assessment.id,
                questionData
            );

            await assessmentMock.deleteAssessment(assessment.id);

            await expect(
                assessmentMock.updateQuestion(
                    question.id,
                    questionData
                )
            ).rejects.toThrow("Assessment not found.");
        });

        test("rejects question updates for a published assessment", async () => {
            await expect(
                assessmentMock.updateQuestion(1, questionData)
            ).rejects.toThrow(
                "Only draft assessments can be modified."
            );
        });

        test("rejects question updates for a closed assessment", async () => {
            await assessmentMock.closeAssessment(1);

            await expect(
                assessmentMock.updateQuestion(1, questionData)
            ).rejects.toThrow(
                "Only draft assessments can be modified."
            );
        });

        test.each([
            { user: { id: 1, roles: ["LEARNER"] } },
            { user: { id: 3, roles: ["ADMIN"] } },
            null
        ])("rejects unauthorized question updates: %j", async (session) => {
            const assessment = await createDraftAssessment();

            const question = await assessmentMock.addQuestion(
                assessment.id,
                questionData
            );

            loadSession.mockReturnValue(session);

            await expect(
                assessmentMock.updateQuestion(
                    question.id,
                    questionData
                )
            ).rejects.toThrow("Trainer access required.");
        });

        test("allows question updates by a user with multiple roles including trainer", async () => {
            const assessment = await createDraftAssessment();

            const question = await assessmentMock.addQuestion(
                assessment.id,
                questionData
            );

            loadSession.mockReturnValue({
                user: {
                    id: trainerId,
                    roles: ["LEARNER", "TRAINER"]
                }
            });

            const updated = await assessmentMock.updateQuestion(
                question.id,
                {
                    ...questionData,
                    points: 25
                }
            );

            expect(updated.points).toBe(25);
        });

        test.each([
            [
                { questionText: "   " },
                "Question text is required."
            ],
            [
                { points: null },
                "Question points are required."
            ],
            [
                { points: 0 },
                "Question points must be greater than zero."
            ],
            [
                { displayOrder: null },
                "Display order is required."
            ],
            [
                { displayOrder: -1 },
                "Display order must be greater than zero."
            ]
        ])("rejects invalid question updates: %j", async (changes, message) => {
            const assessment = await createDraftAssessment();

            const question = await assessmentMock.addQuestion(
                assessment.id,
                questionData
            );

            await expect(
                assessmentMock.updateQuestion(question.id, {
                    ...questionData,
                    ...changes
                })
            ).rejects.toThrow(message);
        });

        test("trims whitespace from updated question text", async () => {
            const assessment = await createDraftAssessment();

            const question = await assessmentMock.addQuestion(
                assessment.id,
                questionData
            );

            const updated = await assessmentMock.updateQuestion(
                question.id,
                {
                    ...questionData,
                    questionText: "   Updated Question   "
                }
            );

            expect(updated.questionText).toBe("Updated Question");
        });

        test("preserves the original question when update validation fails", async () => {
            const assessment = await createDraftAssessment();

            const question = await assessmentMock.addQuestion(
                assessment.id,
                questionData
            );

            const original = { ...question };

            await expect(
                assessmentMock.updateQuestion(question.id, {
                    questionText: "Changed Question",
                    points: 50,
                    displayOrder: 0
                })
            ).rejects.toThrow(
                "Display order must be greater than zero."
            );

            const questions = await assessmentMock.getQuestions(
                assessment.id
            );

            expect(questions).toEqual([original]);
        });

        test("does not consume a new question ID during an update", async () => {
            const assessment = await createDraftAssessment();

            const first = await assessmentMock.addQuestion(
                assessment.id,
                questionData
            );

            await assessmentMock.updateQuestion(first.id, {
                ...questionData,
                points: 20
            });

            const second = await assessmentMock.addQuestion(
                assessment.id,
                {
                    ...questionData,
                    displayOrder: 2
                }
            );

            expect(second.id).toBe(first.id + 1);
        });

        test("returns a defensive copy after updating a question", async () => {
            const assessment = await createDraftAssessment();

            const question = await assessmentMock.addQuestion(
                assessment.id,
                questionData
            );

            const updated = await assessmentMock.updateQuestion(
                question.id,
                {
                    ...questionData,
                    points: 20
                }
            );

            updated.questionText = "Unauthorized Change";
            updated.points = 999;

            const questions = await assessmentMock.getQuestions(
                assessment.id
            );

            expect(questions[0].questionText).toBe(
                questionData.questionText
            );

            expect(questions[0].points).toBe(20);
        });

        test("does not mutate the original question update request", async () => {
            const assessment = await createDraftAssessment();

            const question = await assessmentMock.addQuestion(
                assessment.id,
                questionData
            );

            const request = {
                ...questionData,
                questionText: "   Updated Question   "
            };

            const original = { ...request };

            await assessmentMock.updateQuestion(
                question.id,
                request
            );

            expect(request).toEqual(original);
        });

        test("reflects updated display order in question retrieval", async () => {
            const assessment = await createDraftAssessment();

            const first = await assessmentMock.addQuestion(
                assessment.id,
                questionData
            );

            const second = await assessmentMock.addQuestion(
                assessment.id,
                {
                    ...questionData,
                    displayOrder: 2
                }
            );

            await assessmentMock.updateQuestion(first.id, {
                ...questionData,
                displayOrder: 3
            });

            const questions = await assessmentMock.getQuestions(
                assessment.id
            );

            expect(
                questions.map(question => question.id)
            ).toEqual([second.id, first.id]);
        });

        test("soft deletes a question belonging to a draft assessment", async () => {
            const assessment = await createDraftAssessment();

            const question = await assessmentMock.addQuestion(
                assessment.id,
                questionData
            );

            await expect(
                assessmentMock.deleteQuestion(question.id)
            ).resolves.toBeUndefined();
        });

        test("excludes deleted questions from standalone question retrieval", async () => {
            const assessment = await createDraftAssessment();

            const question = await assessmentMock.addQuestion(
                assessment.id,
                questionData
            );

            await assessmentMock.deleteQuestion(question.id);

            await expect(
                assessmentMock.getQuestions(assessment.id)
            ).resolves.toEqual([]);
        });

        test("excludes deleted questions from assessment details", async () => {
            const assessment = await createDraftAssessment();

            const question = await assessmentMock.addQuestion(
                assessment.id,
                questionData
            );

            await assessmentMock.deleteQuestion(question.id);

            const detail = await assessmentMock.getAssessment(
                assessment.id
            );

            expect(detail.questions).toEqual([]);
        });

        test("preserves other questions when deleting a question", async () => {
            const assessment = await createDraftAssessment();

            const first = await assessmentMock.addQuestion(
                assessment.id,
                questionData
            );

            const second = await assessmentMock.addQuestion(
                assessment.id,
                {
                    ...questionData,
                    displayOrder: 2
                }
            );

            await assessmentMock.deleteQuestion(first.id);

            await expect(
                assessmentMock.getQuestions(assessment.id)
            ).resolves.toEqual([second]);
        });

        test("rejects deletion of a nonexistent question", async () => {
            await expect(
                assessmentMock.deleteQuestion(999)
            ).rejects.toThrow("Question not found.");
        });

        test("rejects repeated deletion of a question", async () => {
            const assessment = await createDraftAssessment();

            const question = await assessmentMock.addQuestion(
                assessment.id,
                questionData
            );

            await assessmentMock.deleteQuestion(question.id);

            await expect(
                assessmentMock.deleteQuestion(question.id)
            ).rejects.toThrow("Question not found.");
        });

        test("rejects question deletion for a published assessment", async () => {
            await expect(
                assessmentMock.deleteQuestion(1)
            ).rejects.toThrow(
                "Only draft assessments can be modified."
            );
        });

        test("rejects question deletion for a closed assessment", async () => {
            await assessmentMock.closeAssessment(1);

            await expect(
                assessmentMock.deleteQuestion(1)
            ).rejects.toThrow(
                "Only draft assessments can be modified."
            );
        });

        test("rejects question deletion for a deleted assessment", async () => {
            const assessment = await createDraftAssessment();

            const question = await assessmentMock.addQuestion(
                assessment.id,
                questionData
            );

            await assessmentMock.deleteAssessment(assessment.id);

            await expect(
                assessmentMock.deleteQuestion(question.id)
            ).rejects.toThrow("Assessment not found.");
        });

        test.each([
            { user: { id: 1, roles: ["LEARNER"] } },
            { user: { id: 3, roles: ["ADMIN"] } },
            null
        ])("rejects unauthorized question deletion: %j", async (session) => {
            const assessment = await createDraftAssessment();

            const question = await assessmentMock.addQuestion(
                assessment.id,
                questionData
            );

            loadSession.mockReturnValue(session);

            await expect(
                assessmentMock.deleteQuestion(question.id)
            ).rejects.toThrow("Trainer access required.");
        });

        test("allows question deletion by a user with multiple roles including trainer", async () => {
            const assessment = await createDraftAssessment();

            const question = await assessmentMock.addQuestion(
                assessment.id,
                questionData
            );

            loadSession.mockReturnValue({
                user: {
                    id: trainerId,
                    roles: ["LEARNER", "TRAINER"]
                }
            });

            await expect(
                assessmentMock.deleteQuestion(question.id)
            ).resolves.toBeUndefined();
        });

        test("rejects updates to a deleted question", async () => {
            const assessment = await createDraftAssessment();

            const question = await assessmentMock.addQuestion(
                assessment.id,
                questionData
            );

            await assessmentMock.deleteQuestion(question.id);

            await expect(
                assessmentMock.updateQuestion(
                    question.id,
                    questionData
                )
            ).rejects.toThrow("Question not found.");
        });

        test("does not reuse deleted question IDs", async () => {
            const assessment = await createDraftAssessment();

            const first = await assessmentMock.addQuestion(
                assessment.id,
                questionData
            );

            await assessmentMock.deleteQuestion(first.id);

            const second = await assessmentMock.addQuestion(
                assessment.id,
                questionData
            );

            expect(second.id).toBe(first.id + 1);
        });

        test("preserves a question after an unauthorized deletion attempt", async () => {
            const assessment = await createDraftAssessment();

            const question = await assessmentMock.addQuestion(
                assessment.id,
                questionData
            );

            loadSession.mockReturnValue({
                user: {
                    id: 1,
                    roles: ["LEARNER"]
                }
            });

            await expect(
                assessmentMock.deleteQuestion(question.id)
            ).rejects.toThrow("Trainer access required.");

            loadSession.mockReturnValue({
                user: {
                    id: trainerId,
                    roles: ["TRAINER"]
                }
            });

            await expect(
                assessmentMock.getQuestions(assessment.id)
            ).resolves.toEqual([question]);
        });

        test("preserves published questions after a rejected deletion", async () => {
            const before = await assessmentMock.getQuestions(1);

            await expect(
                assessmentMock.deleteQuestion(1)
            ).rejects.toThrow(
                "Only draft assessments can be modified."
            );

            const after = await assessmentMock.getQuestions(1);

            expect(after).toEqual(before);
        });

        test("excludes a deleted question and its associated options from assessment details", async () => {
            const assessment = await createDraftAssessment();

            const question = await assessmentMock.addQuestion(
                assessment.id,
                questionData
            );

            await assessmentMock.addOption(
                question.id,
                {
                    optionText: "Bundling data and behavior",
                    correct: true,
                    displayOrder: 1
                }
            );

            const before = await assessmentMock.getAssessment(
                assessment.id
            );

            expect(before.questions[0].options).toHaveLength(1);

            await assessmentMock.deleteQuestion(question.id);

            const after = await assessmentMock.getAssessment(
                assessment.id
            );

            expect(after.questions).toEqual([]);
        });

        test("rejects adding an option to a deleted question", async () => {
            const assessment = await createDraftAssessment();

            const question = await assessmentMock.addQuestion(
                assessment.id,
                questionData
            );

            await assessmentMock.deleteQuestion(question.id);

            await expect(
                assessmentMock.addOption(
                    question.id,
                    {
                        optionText: "New Option",
                        correct: true,
                        displayOrder: 1
                    }
                )
            ).rejects.toThrow("Question not found.");
        });

        test("rejects publication when all questions have been deleted", async () => {
            const assessment = await createDraftAssessment();

            const question = await assessmentMock.addQuestion(
                assessment.id,
                questionData
            );

            await assessmentMock.deleteQuestion(question.id);

            await expect(
                assessmentMock.publishAssessment(assessment.id)
            ).rejects.toThrow(
                "Add at least one question before publishing."
            );
        });

        test("ignores deleted incomplete questions during publication validation", async () => {
            const assessment = await createDraftAssessment();

            const validQuestion = await assessmentMock.addQuestion(
                assessment.id,
                questionData
            );

            const incompleteQuestion = await assessmentMock.addQuestion(
                assessment.id,
                {
                    ...questionData,
                    displayOrder: 2
                }
            );

            await assessmentMock.addOption(
                validQuestion.id,
                {
                    optionText: "Correct Answer",
                    correct: true,
                    displayOrder: 1
                }
            );

            await assessmentMock.addOption(
                validQuestion.id,
                {
                    optionText: "Incorrect Answer",
                    correct: false,
                    displayOrder: 2
                }
            );

            await assessmentMock.deleteQuestion(
                incompleteQuestion.id
            );

            const published = await assessmentMock.publishAssessment(
                assessment.id
            );

            expect(published.status).toBe("PUBLISHED");
        });
    });

});
