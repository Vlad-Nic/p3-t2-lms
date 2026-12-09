jest.mock("../../identity/services/session.js", () => ({
    loadSession: jest.fn()
}));

describe("assessmentMock — options", () => {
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

    describe("option management", () => {
        const optionData = {
            optionText: "Bundling data and behavior",
            correct: true,
            displayOrder: 1
        };

        async function createDraftQuestion() {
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
                        points: 10,
                        displayOrder: 1
                    }
                );

            return { assessment, question };
        }

        test("creates an option using the API-compatible signature", async () => {
            const { question } = await createDraftQuestion();

            const option = await assessmentMock.addOption(
                question.id,
                optionData
            );

            expect(option).toEqual({
                id: 21,
                questionId: question.id,
                ...optionData
            });
        });

        test("persists a created option in assessment details", async () => {
            const { assessment, question } =
                await createDraftQuestion();

            const created = await assessmentMock.addOption(
                question.id,
                optionData
            );

            const detail = await assessmentMock.getAssessment(
                assessment.id
            );

            expect(detail.questions[0].options).toHaveLength(1);

            expect(detail.questions[0].options[0]).toMatchObject({
                id: created.id,
                ...optionData
            });
        });

        test("generates unique sequential option IDs", async () => {
            const { question } = await createDraftQuestion();

            const first = await assessmentMock.addOption(
                question.id,
                optionData
            );

            const second = await assessmentMock.addOption(
                question.id,
                {
                    optionText: "Incorrect Answer",
                    correct: false,
                    displayOrder: 2
                }
            );

            expect(first.id).toBe(21);
            expect(second.id).toBe(22);
        });

        test("accepts false as a valid correct-answer flag", async () => {
            const { question } = await createDraftQuestion();

            const option = await assessmentMock.addOption(
                question.id,
                {
                    ...optionData,
                    correct: false
                }
            );

            expect(option.correct).toBe(false);
        });

        test("stores options under their respective questions", async () => {
            const { assessment, question } =
                await createDraftQuestion();

            const secondQuestion =
                await assessmentMock.addQuestion(
                    assessment.id,
                    {
                        questionText: "What is inheritance?",
                        points: 10,
                        displayOrder: 2
                    }
                );

            const firstOption = await assessmentMock.addOption(
                question.id,
                optionData
            );

            const secondOption = await assessmentMock.addOption(
                secondQuestion.id,
                {
                    ...optionData,
                    optionText: "Extending an existing class"
                }
            );

            const detail = await assessmentMock.getAssessment(
                assessment.id
            );

            expect(detail.questions[0].options).toHaveLength(1);
            expect(detail.questions[1].options).toHaveLength(1);

            expect(detail.questions[0].options[0].id)
                .toBe(firstOption.id);

            expect(detail.questions[1].options[0].id)
                .toBe(secondOption.id);
        });

        test("rejects a second correct option without changing the first", async () => {
            const { question } = await createDraftQuestion();
            const first = await assessmentMock.addOption(question.id, optionData);
            await expect(assessmentMock.addOption(question.id, { ...optionData, optionText: "Second", displayOrder: 2 })).rejects.toThrow("A question can have only one correct answer. Unmark the existing correct answer first.");
            expect(await assessmentMock.getOptions(question.id)).toEqual([first]);
        });

        test("rejects an invalid option at save time and still permits a valid publication", async () => {
            const { assessment, question } = await createDraftQuestion();
            await assessmentMock.addOption(question.id, optionData);
            await expect(assessmentMock.addOption(question.id, { ...optionData, displayOrder: 2 })).rejects.toThrow("A question can have only one correct answer. Unmark the existing correct answer first.");
            expect((await assessmentMock.getAssessment(assessment.id)).assessment.status).toBe("DRAFT");
            await assessmentMock.addOption(question.id, { ...optionData, correct: false, displayOrder: 2 });
            expect((await assessmentMock.publishAssessment(assessment.id)).status).toBe("PUBLISHED");
        });

        test("rejects option creation for a nonexistent question", async () => {
            await expect(
                assessmentMock.addOption(999, optionData)
            ).rejects.toThrow("Question not found.");
        });

        test("rejects option creation for a deleted question", async () => {
            const { question } = await createDraftQuestion();

            await assessmentMock.deleteQuestion(question.id);

            await expect(
                assessmentMock.addOption(
                    question.id,
                    optionData
                )
            ).rejects.toThrow("Question not found.");
        });

        test("rejects option creation for a deleted assessment", async () => {
            const { assessment, question } =
                await createDraftQuestion();

            await assessmentMock.deleteAssessment(assessment.id);

            await expect(
                assessmentMock.addOption(
                    question.id,
                    optionData
                )
            ).rejects.toThrow("Assessment not found.");
        });

        test("rejects option creation for a published assessment", async () => {
            await expect(
                assessmentMock.addOption(1, optionData)
            ).rejects.toThrow(
                "Only draft assessments can be modified."
            );
        });

        test("rejects option creation for a closed assessment", async () => {
            await assessmentMock.closeAssessment(1);

            await expect(
                assessmentMock.addOption(1, optionData)
            ).rejects.toThrow(
                "Only draft assessments can be modified."
            );
        });

        test.each([
            { user: { id: 1, roles: ["LEARNER"] } },
            { user: { id: 3, roles: ["ADMIN"] } },
            null
        ])("rejects unauthorized option creation: %j", async (session) => {
            const { question } = await createDraftQuestion();

            loadSession.mockReturnValue(session);

            await expect(
                assessmentMock.addOption(
                    question.id,
                    optionData
                )
            ).rejects.toThrow("Trainer access required.");
        });

        test("allows option creation by a user with multiple roles including trainer", async () => {
            const { question } = await createDraftQuestion();

            loadSession.mockReturnValue({
                user: {
                    id: trainerId,
                    roles: ["LEARNER", "TRAINER"]
                }
            });

            const option = await assessmentMock.addOption(
                question.id,
                optionData
            );

            expect(option.correct).toBe(true);
        });

        test.each([
            "",
            "   ",
            null,
            undefined,
            123
        ])("rejects invalid option text: %j", async (optionText) => {
            const { question } = await createDraftQuestion();

            await expect(
                assessmentMock.addOption(question.id, {
                    ...optionData,
                    optionText
                })
            ).rejects.toThrow("Option text is required.");
        });

        test("trims whitespace from option text", async () => {
            const { question } = await createDraftQuestion();

            const option = await assessmentMock.addOption(
                question.id,
                {
                    ...optionData,
                    optionText: "   Correct Answer   "
                }
            );

            expect(option.optionText).toBe("Correct Answer");
        });

        test.each([
            null,
            undefined
        ])("rejects a missing correct-answer flag: %j", async (correct) => {
            const { question } = await createDraftQuestion();

            await expect(
                assessmentMock.addOption(question.id, {
                    ...optionData,
                    correct
                })
            ).rejects.toThrow(
                "Correct-answer flag is required."
            );
        });

        test.each([
            "true",
            "false",
            1,
            0
        ])("rejects a non-Boolean correct-answer flag: %j", async (correct) => {
            const { question } = await createDraftQuestion();

            await expect(
                assessmentMock.addOption(question.id, {
                    ...optionData,
                    correct
                })
            ).rejects.toThrow(
                "Correct-answer flag must be a boolean."
            );
        });

        test.each([
            null,
            undefined
        ])("rejects missing option display order: %j", async (displayOrder) => {
            const { question } = await createDraftQuestion();

            await expect(
                assessmentMock.addOption(question.id, {
                    ...optionData,
                    displayOrder
                })
            ).rejects.toThrow(
                "Display order is required."
            );
        });

        test.each([
            0,
            -1,
            1.5,
            NaN,
            Infinity,
            "1"
        ])("rejects invalid option display order: %j", async (displayOrder) => {
            const { question } = await createDraftQuestion();

            await expect(
                assessmentMock.addOption(question.id, {
                    ...optionData,
                    displayOrder
                })
            ).rejects.toThrow(
                "Display order must be greater than zero."
            );
        });

        test("does not persist an invalid option", async () => {
            const { assessment, question } =
                await createDraftQuestion();

            await expect(
                assessmentMock.addOption(question.id, {
                    ...optionData,
                    displayOrder: 0
                })
            ).rejects.toThrow(
                "Display order must be greater than zero."
            );

            const detail = await assessmentMock.getAssessment(
                assessment.id
            );

            expect(detail.questions[0].options).toEqual([]);
        });

        test("does not consume an option ID when validation fails", async () => {
            const { question } = await createDraftQuestion();

            await expect(
                assessmentMock.addOption(question.id, {
                    ...optionData,
                    optionText: ""
                })
            ).rejects.toThrow("Option text is required.");

            const option = await assessmentMock.addOption(
                question.id,
                optionData
            );

            expect(option.id).toBe(21);
        });

        test("returns a defensive copy of the created option", async () => {
            const { assessment, question } =
                await createDraftQuestion();

            const option = await assessmentMock.addOption(
                question.id,
                optionData
            );

            option.optionText = "Unauthorized Change";
            option.correct = false;
            option.displayOrder = 99;

            const detail = await assessmentMock.getAssessment(
                assessment.id
            );

            expect(detail.questions[0].options[0])
                .toMatchObject(optionData);
        });

        test("does not mutate the original option creation request", async () => {
            const { question } = await createDraftQuestion();

            const request = {
                ...optionData,
                optionText: "   Correct Answer   "
            };

            const original = { ...request };

            await assessmentMock.addOption(
                question.id,
                request
            );

            expect(request).toEqual(original);
        });

        test("retrieves options using the standalone option response structure", async () => {
            const { question } = await createDraftQuestion();

            const created = await assessmentMock.addOption(
                question.id,
                optionData
            );

            const options = await assessmentMock.getOptions(
                question.id
            );

            expect(options).toEqual([
                {
                    id: created.id,
                    questionId: question.id,
                    ...optionData
                }
            ]);
        });

        test("returns an empty array for a question without options", async () => {
            const { question } = await createDraftQuestion();

            await expect(
                assessmentMock.getOptions(question.id)
            ).resolves.toEqual([]);
        });

        test("retrieves options from a published assessment", async () => {
            const options = await assessmentMock.getOptions(1);

            expect(options).toHaveLength(4);

            expect(
                options.filter(option => option.correct)
            ).toHaveLength(1);

            expect(
                options.find(option => option.correct).optionText
            ).toBe("extends");
        });

        test("retrieves options from a closed assessment", async () => {
            await assessmentMock.closeAssessment(1);

            const options = await assessmentMock.getOptions(1);

            expect(options).toHaveLength(4);
        });

        test("retrieves only options belonging to the requested question", async () => {
            const { assessment, question } =
                await createDraftQuestion();

            const secondQuestion =
                await assessmentMock.addQuestion(
                    assessment.id,
                    {
                        questionText: "What is inheritance?",
                        points: 10,
                        displayOrder: 2
                    }
                );

            const firstOption = await assessmentMock.addOption(
                question.id,
                optionData
            );

            const secondOption = await assessmentMock.addOption(
                secondQuestion.id,
                {
                    ...optionData,
                    optionText: "Extending a class"
                }
            );

            await expect(
                assessmentMock.getOptions(question.id)
            ).resolves.toEqual([firstOption]);

            await expect(
                assessmentMock.getOptions(secondQuestion.id)
            ).resolves.toEqual([secondOption]);
        });

        test("sorts options by ascending display order", async () => {
            const { question } = await createDraftQuestion();

            for (const displayOrder of [3, 1, 2]) {
                await assessmentMock.addOption(
                    question.id,
                    {
                        ...optionData,
                        correct: false,
                        optionText: `Option ${displayOrder}`,
                        displayOrder
                    }
                );
            }

            const options = await assessmentMock.getOptions(
                question.id
            );

            expect(
                options.map(option => option.displayOrder)
            ).toEqual([1, 2, 3]);
        });

        test("sorts options with identical display orders by ascending ID", async () => {
            const { question } = await createDraftQuestion();

            const first = await assessmentMock.addOption(
                question.id,
                optionData
            );

            const second = await assessmentMock.addOption(
                question.id,
                {
                    ...optionData,
                    correct: false,
                    optionText: "Second Option"
                }
            );

            const options = await assessmentMock.getOptions(
                question.id
            );

            expect(
                options.map(option => option.id)
            ).toEqual([first.id, second.id]);
        });

        test("rejects option retrieval for a nonexistent question", async () => {
            await expect(
                assessmentMock.getOptions(999)
            ).rejects.toThrow("Question not found.");
        });

        test("rejects option retrieval for a deleted question", async () => {
            const { question } = await createDraftQuestion();

            await assessmentMock.addOption(
                question.id,
                optionData
            );

            await assessmentMock.deleteQuestion(question.id);

            await expect(
                assessmentMock.getOptions(question.id)
            ).rejects.toThrow("Question not found.");
        });

        test("rejects option retrieval for a deleted assessment", async () => {
            const { assessment, question } =
                await createDraftQuestion();

            await assessmentMock.addOption(
                question.id,
                optionData
            );

            await assessmentMock.deleteAssessment(assessment.id);

            await expect(
                assessmentMock.getOptions(question.id)
            ).rejects.toThrow("Assessment not found.");
        });

        test.each([
            { user: { id: 1, roles: ["LEARNER"] } },
            { user: { id: 3, roles: ["ADMIN"] } },
            null
        ])("rejects unauthorized option retrieval: %j", async (session) => {
            loadSession.mockReturnValue(session);

            await expect(
                assessmentMock.getOptions(1)
            ).rejects.toThrow("Trainer access required.");
        });

        test("allows option retrieval by a user with multiple roles including trainer", async () => {
            loadSession.mockReturnValue({
                user: {
                    id: trainerId,
                    roles: ["LEARNER", "TRAINER"]
                }
            });

            const options = await assessmentMock.getOptions(1);

            expect(options).toHaveLength(4);
        });

        test("returns defensive copies of retrieved options", async () => {
            const { question } = await createDraftQuestion();

            const created = await assessmentMock.addOption(
                question.id,
                optionData
            );

            const options = await assessmentMock.getOptions(
                question.id
            );

            options[0].optionText = "Unauthorized Change";
            options[0].correct = false;
            options[0].displayOrder = 99;

            await expect(
                assessmentMock.getOptions(question.id)
            ).resolves.toEqual([created]);
        });

        test("returns a defensive copy of the option array", async () => {
            const { question } = await createDraftQuestion();

            const created = await assessmentMock.addOption(
                question.id,
                optionData
            );

            const options = await assessmentMock.getOptions(
                question.id
            );

            options.pop();

            options.push({
                id: 999,
                questionId: question.id,
                optionText: "Injected Option",
                correct: false,
                displayOrder: 2
            });

            await expect(
                assessmentMock.getOptions(question.id)
            ).resolves.toEqual([created]);
        });

        test("updates the editable fields of a draft option", async () => {
            const { question } = await createDraftQuestion();

            const created = await assessmentMock.addOption(
                question.id,
                optionData
            );

            const updatedData = {
                optionText: "Updated Answer",
                correct: false,
                displayOrder: 3
            };

            const updated = await assessmentMock.updateOption(
                created.id,
                updatedData
            );

            expect(updated).toEqual({
                ...created,
                ...updatedData
            });

            await expect(
                assessmentMock.getOptions(question.id)
            ).resolves.toEqual([updated]);
        });

        test("preserves option identity and parent question during updates", async () => {
            const { question } = await createDraftQuestion();

            const created = await assessmentMock.addOption(
                question.id,
                optionData
            );

            const updated = await assessmentMock.updateOption(
                created.id,
                {
                    ...optionData,
                    id: 999,
                    questionId: 999
                }
            );

            expect(updated.id).toBe(created.id);
            expect(updated.questionId).toBe(question.id);
        });

        test("reflects option updates in nested assessment details", async () => {
            const { assessment, question } =
                await createDraftQuestion();

            const created = await assessmentMock.addOption(
                question.id,
                optionData
            );

            const updatedData = {
                optionText: "Updated Answer",
                correct: false,
                displayOrder: 2
            };

            await assessmentMock.updateOption(
                created.id,
                updatedData
            );

            const detail = await assessmentMock.getAssessment(
                assessment.id
            );

            expect(detail.questions[0].options[0])
                .toMatchObject({
                    id: created.id,
                    ...updatedData
                });
        });

        test("preserves other options when updating an option", async () => {
            const { question } = await createDraftQuestion();

            const first = await assessmentMock.addOption(
                question.id,
                optionData
            );

            const second = await assessmentMock.addOption(
                question.id,
                {
                    optionText: "Incorrect Answer",
                    correct: false,
                    displayOrder: 2
                }
            );

            await assessmentMock.updateOption(
                first.id,
                {
                    ...optionData,
                    optionText: "Updated Answer"
                }
            );

            const options = await assessmentMock.getOptions(
                question.id
            );

            expect(
                options.find(option => option.id === second.id)
            ).toEqual(second);
        });

        test("allows an incorrect option to become correct", async () => {
            const { question } = await createDraftQuestion();

            const created = await assessmentMock.addOption(
                question.id,
                {
                    ...optionData,
                    correct: false
                }
            );

            const updated = await assessmentMock.updateOption(
                created.id,
                optionData
            );

            expect(updated.correct).toBe(true);
        });

        test("rejects making a second option correct without mutating either option", async () => {
            const { question } = await createDraftQuestion();
            const first = await assessmentMock.addOption(question.id, optionData);
            const second = await assessmentMock.addOption(question.id, { ...optionData, correct: false, displayOrder: 2 });
            await expect(assessmentMock.updateOption(second.id, { ...optionData, optionText: "Changed", correct: true, displayOrder: 2 })).rejects.toThrow("A question can have only one correct answer. Unmark the existing correct answer first.");
            expect(await assessmentMock.getOptions(question.id)).toEqual([first, second]);
        });

        test("allows changing the correct answer after clearing the previous one", async () => {
            const { assessment, question } = await createDraftQuestion();
            const first = await assessmentMock.addOption(question.id, optionData);
            const second = await assessmentMock.addOption(question.id, { ...optionData, correct: false, displayOrder: 2 });
            await assessmentMock.updateOption(first.id, { ...optionData, correct: false });
            await assessmentMock.updateOption(second.id, { ...optionData, correct: true, displayOrder: 2 });
            expect((await assessmentMock.publishAssessment(assessment.id)).status).toBe("PUBLISHED");
        });

        test("rejects updates to a nonexistent option", async () => {
            await expect(
                assessmentMock.updateOption(999, optionData)
            ).rejects.toThrow("Option not found.");
        });

        test("rejects option updates when the parent question is deleted", async () => {
            const { question } = await createDraftQuestion();

            const option = await assessmentMock.addOption(
                question.id,
                optionData
            );

            await assessmentMock.deleteQuestion(question.id);

            await expect(
                assessmentMock.updateOption(
                    option.id,
                    optionData
                )
            ).rejects.toThrow("Question not found.");
        });

        test("rejects option updates when the parent assessment is deleted", async () => {
            const { assessment, question } =
                await createDraftQuestion();

            const option = await assessmentMock.addOption(
                question.id,
                optionData
            );

            await assessmentMock.deleteAssessment(assessment.id);

            await expect(
                assessmentMock.updateOption(
                    option.id,
                    optionData
                )
            ).rejects.toThrow("Assessment not found.");
        });

        test("rejects option updates for published assessments", async () => {
            await expect(
                assessmentMock.updateOption(1, optionData)
            ).rejects.toThrow(
                "Only draft assessments can be modified."
            );
        });

        test("rejects option updates for closed assessments", async () => {
            await assessmentMock.closeAssessment(1);

            await expect(
                assessmentMock.updateOption(1, optionData)
            ).rejects.toThrow(
                "Only draft assessments can be modified."
            );
        });

        test.each([
            { user: { id: 1, roles: ["LEARNER"] } },
            { user: { id: 3, roles: ["ADMIN"] } },
            null
        ])("rejects unauthorized option updates: %j", async (session) => {
            const { question } = await createDraftQuestion();

            const option = await assessmentMock.addOption(
                question.id,
                optionData
            );

            loadSession.mockReturnValue(session);

            await expect(
                assessmentMock.updateOption(
                    option.id,
                    optionData
                )
            ).rejects.toThrow("Trainer access required.");
        });

        test("allows option updates by a user with multiple roles including trainer", async () => {
            const { question } = await createDraftQuestion();

            const option = await assessmentMock.addOption(
                question.id,
                optionData
            );

            loadSession.mockReturnValue({
                user: {
                    id: trainerId,
                    roles: ["LEARNER", "TRAINER"]
                }
            });

            const updated = await assessmentMock.updateOption(
                option.id,
                {
                    ...optionData,
                    optionText: "Updated Answer"
                }
            );

            expect(updated.optionText).toBe("Updated Answer");
        });

        test.each([
            [
                { optionText: "" },
                "Option text is required."
            ],
            [
                { optionText: "   " },
                "Option text is required."
            ],
            [
                { correct: null },
                "Correct-answer flag is required."
            ],
            [
                { correct: "true" },
                "Correct-answer flag must be a boolean."
            ],
            [
                { displayOrder: null },
                "Display order is required."
            ],
            [
                { displayOrder: 0 },
                "Display order must be greater than zero."
            ]
        ])("rejects invalid option update %j", async (changes, message) => {
            const { question } = await createDraftQuestion();

            const option = await assessmentMock.addOption(
                question.id,
                optionData
            );

            await expect(
                assessmentMock.updateOption(
                    option.id,
                    {
                        ...optionData,
                        ...changes
                    }
                )
            ).rejects.toThrow(message);
        });

        test("trims whitespace from updated option text", async () => {
            const { question } = await createDraftQuestion();

            const option = await assessmentMock.addOption(
                question.id,
                optionData
            );

            const updated = await assessmentMock.updateOption(
                option.id,
                {
                    ...optionData,
                    optionText: "   Updated Answer   "
                }
            );

            expect(updated.optionText).toBe("Updated Answer");
        });

        test("preserves original option data after an invalid update", async () => {
            const { question } = await createDraftQuestion();

            const created = await assessmentMock.addOption(
                question.id,
                optionData
            );

            await expect(
                assessmentMock.updateOption(
                    created.id,
                    {
                        optionText: "Changed Answer",
                        correct: false,
                        displayOrder: 0
                    }
                )
            ).rejects.toThrow(
                "Display order must be greater than zero."
            );

            await expect(
                assessmentMock.getOptions(question.id)
            ).resolves.toEqual([created]);
        });

        test("does not consume a new option ID during an update", async () => {
            const { question } = await createDraftQuestion();

            const first = await assessmentMock.addOption(
                question.id,
                optionData
            );

            await assessmentMock.updateOption(
                first.id,
                {
                    ...optionData,
                    optionText: "Updated Answer"
                }
            );

            const second = await assessmentMock.addOption(
                question.id,
                {
                    ...optionData,
                    correct: false,
                    displayOrder: 2
                }
            );

            expect(second.id).toBe(first.id + 1);
        });

        test("returns a defensive copy of an updated option", async () => {
            const { question } = await createDraftQuestion();

            const created = await assessmentMock.addOption(
                question.id,
                optionData
            );

            const updatedData = {
                optionText: "Updated Answer",
                correct: false,
                displayOrder: 2
            };

            const updated = await assessmentMock.updateOption(
                created.id,
                updatedData
            );

            updated.optionText = "Unauthorized Change";
            updated.correct = true;
            updated.displayOrder = 99;

            await expect(
                assessmentMock.getOptions(question.id)
            ).resolves.toEqual([
                {
                    ...created,
                    ...updatedData
                }
            ]);
        });

        test("does not mutate the option update request", async () => {
            const { question } = await createDraftQuestion();

            const created = await assessmentMock.addOption(
                question.id,
                optionData
            );

            const request = {
                ...optionData,
                optionText: "   Updated Answer   "
            };

            const original = { ...request };

            await assessmentMock.updateOption(
                created.id,
                request
            );

            expect(request).toEqual(original);
        });

        test("sorts options according to their updated display order", async () => {
            const { question } = await createDraftQuestion();

            const first = await assessmentMock.addOption(
                question.id,
                optionData
            );

            const second = await assessmentMock.addOption(
                question.id,
                {
                    optionText: "Second Answer",
                    correct: false,
                    displayOrder: 2
                }
            );

            await assessmentMock.updateOption(
                first.id,
                {
                    ...optionData,
                    displayOrder: 3
                }
            );

            const options = await assessmentMock.getOptions(
                question.id
            );

            expect(
                options.map(option => option.id)
            ).toEqual([second.id, first.id]);
        });

        test("soft deletes an option belonging to a draft assessment", async () => {
            const { question } = await createDraftQuestion();

            const option = await assessmentMock.addOption(
                question.id,
                optionData
            );

            await expect(
                assessmentMock.deleteOption(option.id)
            ).resolves.toBeUndefined();
        });

        test("excludes deleted options from standalone option retrieval", async () => {
            const { question } = await createDraftQuestion();

            const option = await assessmentMock.addOption(
                question.id,
                optionData
            );

            await assessmentMock.deleteOption(option.id);

            await expect(
                assessmentMock.getOptions(question.id)
            ).resolves.toEqual([]);
        });

        test("excludes deleted options from nested assessment details", async () => {
            const { assessment, question } =
                await createDraftQuestion();

            const option = await assessmentMock.addOption(
                question.id,
                optionData
            );

            await assessmentMock.deleteOption(option.id);

            const detail = await assessmentMock.getAssessment(
                assessment.id
            );

            expect(detail.questions).toHaveLength(1);
            expect(detail.questions[0].options).toEqual([]);
        });

        test("preserves other options when deleting an option", async () => {
            const { question } = await createDraftQuestion();

            const first = await assessmentMock.addOption(
                question.id,
                optionData
            );

            const second = await assessmentMock.addOption(
                question.id,
                {
                    optionText: "Second Answer",
                    correct: false,
                    displayOrder: 2
                }
            );

            await assessmentMock.deleteOption(first.id);

            await expect(
                assessmentMock.getOptions(question.id)
            ).resolves.toEqual([second]);
        });

        test("rejects deletion of a nonexistent option", async () => {
            await expect(
                assessmentMock.deleteOption(999)
            ).rejects.toThrow("Option not found.");
        });

        test("rejects repeated deletion of an option", async () => {
            const { question } = await createDraftQuestion();

            const option = await assessmentMock.addOption(
                question.id,
                optionData
            );

            await assessmentMock.deleteOption(option.id);

            await expect(
                assessmentMock.deleteOption(option.id)
            ).rejects.toThrow("Option not found.");
        });

        test("rejects option deletion for published assessments", async () => {
            await expect(
                assessmentMock.deleteOption(1)
            ).rejects.toThrow(
                "Only draft assessments can be modified."
            );
        });

        test("rejects option deletion for closed assessments", async () => {
            await assessmentMock.closeAssessment(1);

            await expect(
                assessmentMock.deleteOption(1)
            ).rejects.toThrow(
                "Only draft assessments can be modified."
            );
        });

        test("rejects option deletion when the parent question is deleted", async () => {
            const { question } = await createDraftQuestion();

            const option = await assessmentMock.addOption(
                question.id,
                optionData
            );

            await assessmentMock.deleteQuestion(question.id);

            await expect(
                assessmentMock.deleteOption(option.id)
            ).rejects.toThrow("Question not found.");
        });

        test("rejects option deletion when the parent assessment is deleted", async () => {
            const { assessment, question } =
                await createDraftQuestion();

            const option = await assessmentMock.addOption(
                question.id,
                optionData
            );

            await assessmentMock.deleteAssessment(assessment.id);

            await expect(
                assessmentMock.deleteOption(option.id)
            ).rejects.toThrow("Assessment not found.");
        });

        test.each([
            { user: { id: 1, roles: ["LEARNER"] } },
            { user: { id: 3, roles: ["ADMIN"] } },
            null
        ])("rejects unauthorized option deletion: %j", async (session) => {
            const { question } = await createDraftQuestion();

            const option = await assessmentMock.addOption(
                question.id,
                optionData
            );

            loadSession.mockReturnValue(session);

            await expect(
                assessmentMock.deleteOption(option.id)
            ).rejects.toThrow("Trainer access required.");
        });

        test("allows option deletion by a user with multiple roles including trainer", async () => {
            const { question } = await createDraftQuestion();

            const option = await assessmentMock.addOption(
                question.id,
                optionData
            );

            loadSession.mockReturnValue({
                user: {
                    id: trainerId,
                    roles: ["LEARNER", "TRAINER"]
                }
            });

            await expect(
                assessmentMock.deleteOption(option.id)
            ).resolves.toBeUndefined();
        });

        test("rejects updates to a deleted option", async () => {
            const { question } = await createDraftQuestion();

            const option = await assessmentMock.addOption(
                question.id,
                optionData
            );

            await assessmentMock.deleteOption(option.id);

            await expect(
                assessmentMock.updateOption(
                    option.id,
                    optionData
                )
            ).rejects.toThrow("Option not found.");
        });

        test("does not reuse deleted option IDs", async () => {
            const { question } = await createDraftQuestion();

            const first = await assessmentMock.addOption(
                question.id,
                optionData
            );

            await assessmentMock.deleteOption(first.id);

            const second = await assessmentMock.addOption(
                question.id,
                optionData
            );

            expect(second.id).toBe(first.id + 1);
        });

        test("preserves an option after an unauthorized deletion attempt", async () => {
            const { question } = await createDraftQuestion();

            const option = await assessmentMock.addOption(
                question.id,
                optionData
            );

            loadSession.mockReturnValue({
                user: {
                    id: 1,
                    roles: ["LEARNER"]
                }
            });

            await expect(
                assessmentMock.deleteOption(option.id)
            ).rejects.toThrow("Trainer access required.");

            loadSession.mockReturnValue({
                user: {
                    id: trainerId,
                    roles: ["TRAINER"]
                }
            });

            await expect(
                assessmentMock.getOptions(question.id)
            ).resolves.toEqual([option]);
        });

        test("preserves published options after a rejected deletion", async () => {
            const before = await assessmentMock.getOptions(1);

            await expect(
                assessmentMock.deleteOption(1)
            ).rejects.toThrow(
                "Only draft assessments can be modified."
            );

            const after = await assessmentMock.getOptions(1);

            expect(after).toEqual(before);
        });

        test("rejects publication when deletion leaves fewer than two active options", async () => {
            const { assessment, question } =
                await createDraftQuestion();

            await assessmentMock.addOption(
                question.id,
                optionData
            );

            const incorrect = await assessmentMock.addOption(
                question.id,
                {
                    optionText: "Incorrect Answer",
                    correct: false,
                    displayOrder: 2
                }
            );

            await assessmentMock.deleteOption(incorrect.id);

            await expect(
                assessmentMock.publishAssessment(assessment.id)
            ).rejects.toThrow(
                "Every question needs at least two options and a correct answer."
            );
        });

        test("rejects publication when the only correct option is deleted", async () => {
            const { assessment, question } =
                await createDraftQuestion();

            const correct = await assessmentMock.addOption(
                question.id,
                optionData
            );

            for (const displayOrder of [2, 3]) {
                await assessmentMock.addOption(
                    question.id,
                    {
                        optionText: `Incorrect Answer ${displayOrder}`,
                        correct: false,
                        displayOrder
                    }
                );
            }

            await assessmentMock.deleteOption(correct.id);

            await expect(
                assessmentMock.publishAssessment(assessment.id)
            ).rejects.toThrow(
                "Every question needs at least two options and a correct answer."
            );
        });

        test("allows a replacement correct answer after deleting the original", async () => {
            const { assessment, question } = await createDraftQuestion();
            const original = await assessmentMock.addOption(question.id, optionData);
            await assessmentMock.addOption(question.id, { ...optionData, correct: false, displayOrder: 2 });
            await assessmentMock.deleteOption(original.id);
            await assessmentMock.addOption(question.id, { ...optionData, correct: true, displayOrder: 3 });
            expect((await assessmentMock.publishAssessment(assessment.id)).status).toBe("PUBLISHED");
        });

        test("preserves draft status when deleted options invalidate publication", async () => {
            const { assessment, question } =
                await createDraftQuestion();

            const option = await assessmentMock.addOption(
                question.id,
                optionData
            );

            await assessmentMock.deleteOption(option.id);

            await expect(
                assessmentMock.publishAssessment(assessment.id)
            ).rejects.toThrow(
                "Every question needs at least two options and a correct answer."
            );

            const detail = await assessmentMock.getAssessment(
                assessment.id
            );

            expect(detail.assessment.status).toBe("DRAFT");
        });
    });

});
