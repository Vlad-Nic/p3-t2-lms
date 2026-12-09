jest.mock("../../identity/services/session.js", () => ({
    loadSession: jest.fn()
}));

describe("assessmentMock — results", () => {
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

    describe("assessment results management", () => {
        const learnerId = 10;
        const secondLearnerId = 11;
        const adminId = 3;

        function signIn(id, roles) {
            loadSession.mockReturnValue({
                user: { id, roles }
            });
        }

        function signInAsTrainer() {
            signIn(trainerId, ["TRAINER"]);
        }

        function signInAsAdmin() {
            signIn(adminId, ["ADMIN"]);
        }

        function correctAnswers() {
            return [
                { questionId: 1, selectedOptionId: 2 },
                { questionId: 2, selectedOptionId: 7 },
                { questionId: 3, selectedOptionId: 11 },
                { questionId: 4, selectedOptionId: 13 },
                { questionId: 5, selectedOptionId: 20 }
            ];
        }

        async function createAttempt(id = learnerId) {
            signIn(id, ["LEARNER"]);

            await enrollmentMock.enroll(courseId);

            return assessmentMock.submitAssessment(
                1,
                correctAnswers()
            );
        }

        async function createSecondAssessment() {
            signInAsTrainer();

            const assessment =
                await assessmentMock.createAssessment(
                    courseId,
                    assessmentData
                );

            const question =
                await assessmentMock.addQuestion(
                    assessment.id,
                    {
                        questionText: "Practice question",
                        points: 10,
                        displayOrder: 1
                    }
                );

            const correct =
                await assessmentMock.addOption(
                    question.id,
                    {
                        optionText: "Correct answer",
                        correct: true,
                        displayOrder: 1
                    }
                );

            await assessmentMock.addOption(
                question.id,
                {
                    optionText: "Incorrect answer",
                    correct: false,
                    displayOrder: 2
                }
            );

            await assessmentMock.publishAssessment(
                assessment.id
            );

            return {
                assessment,
                answers: [
                    {
                        questionId: question.id,
                        selectedOptionId: correct.id
                    }
                ]
            };
        }

        const resultMethods = [
            ["getAssessmentResults", [1]],
            ["getLearnerAssessmentResults", [1, learnerId]],
            ["getResultDetails", [1]]
        ];

        // Authorization

        test.each(resultMethods)(
            "rejects unauthenticated access to %s",
            async (method, args) => {
                loadSession.mockReturnValue(null);

                await expect(
                    assessmentMock[method](...args)
                ).rejects.toThrow("Authentication required.");
            }
        );

        test.each(resultMethods)(
            "rejects learner access to %s",
            async (method, args) => {
                await createAttempt();

                await expect(
                    assessmentMock[method](...args)
                ).rejects.toThrow(
                    "Trainer or administrator access required."
                );
            }
        );

        test.each([
            ["TRAINER"],
            ["ADMIN"],
            ["TRAINER", "ADMIN"],
            ["LEARNER", "TRAINER"],
            ["LEARNER", "ADMIN"]
        ].map(roles => [roles]))(
            "allows result access with roles %j",
            async roles => {
                const result = await createAttempt();

                signIn(trainerId, roles);

                expect(
                    await assessmentMock.getAssessmentResults(1)
                ).toEqual([result.attempt]);

                expect(
                    await assessmentMock.getLearnerAssessmentResults(
                        1,
                        learnerId
                    )
                ).toEqual([result.attempt]);

                expect(
                    await assessmentMock.getResultDetails(
                        result.attempt.id
                    )
                ).toEqual(result);
            }
        );

        // Assessment results

        test("returns empty results for an assessment without attempts", async () => {
            expect(
                await assessmentMock.getAssessmentResults(1)
            ).toEqual([]);
        });

        test("returns results for all learners in newest-first order", async () => {
            const first = await createAttempt();

            const second =
                await createAttempt(secondLearnerId);

            signInAsTrainer();

            expect(
                await assessmentMock.getAssessmentResults(1)
            ).toEqual([
                second.attempt,
                first.attempt
            ]);
        });

        test("returns all retakes for the same learner", async () => {
            const first = await createAttempt();

            const second =
                await assessmentMock.submitAssessment(
                    1,
                    correctAnswers()
                );

            signInAsTrainer();

            expect(
                await assessmentMock.getAssessmentResults(1)
            ).toEqual([
                second.attempt,
                first.attempt
            ]);
        });

        test("isolates results between assessments", async () => {
            const { assessment, answers } =
                await createSecondAssessment();

            const first = await createAttempt();

            const second =
                await assessmentMock.submitAssessment(
                    assessment.id,
                    answers
                );

            signInAsTrainer();

            expect(
                await assessmentMock.getAssessmentResults(1)
            ).toEqual([first.attempt]);

            expect(
                await assessmentMock.getAssessmentResults(
                    assessment.id
                )
            ).toEqual([second.attempt]);
        });

        test("allows result lookup for a draft assessment", async () => {
            const draft =
                await assessmentMock.createAssessment(
                    courseId,
                    assessmentData
                );

            expect(
                await assessmentMock.getAssessmentResults(
                    draft.id
                )
            ).toEqual([]);
        });

        test("preserves results after assessment closure", async () => {
            const result = await createAttempt();

            signInAsTrainer();

            await assessmentMock.closeAssessment(1);

            expect(
                await assessmentMock.getAssessmentResults(1)
            ).toEqual([result.attempt]);

            expect(
                await assessmentMock.getResultDetails(
                    result.attempt.id
                )
            ).toEqual(result);
        });

        test("preserves results after enrollment cancellation", async () => {
            const result = await createAttempt();

            await enrollmentMock.cancelEnrollment(
                result.attempt.enrollmentId
            );

            signInAsAdmin();

            expect(
                await assessmentMock.getAssessmentResults(1)
            ).toEqual([result.attempt]);

            expect(
                await assessmentMock.getLearnerAssessmentResults(
                    1,
                    learnerId
                )
            ).toEqual([result.attempt]);

            expect(
                await assessmentMock.getResultDetails(
                    result.attempt.id
                )
            ).toEqual(result);
        });

        // Assessment existence validation

        test.each([
            ["getAssessmentResults", []],
            ["getLearnerAssessmentResults", [learnerId]]
        ])(
            "rejects nonexistent assessments through %s",
            async (method, args) => {
                await expect(
                    assessmentMock[method](999, ...args)
                ).rejects.toThrow("Assessment not found.");
            }
        );

        test.each([
            ["getAssessmentResults", []],
            ["getLearnerAssessmentResults", [learnerId]]
        ])(
            "rejects deleted assessments through %s",
            async (method, args) => {
                const draft =
                    await assessmentMock.createAssessment(
                        courseId,
                        assessmentData
                    );

                await assessmentMock.deleteAssessment(draft.id);

                await expect(
                    assessmentMock[method](draft.id, ...args)
                ).rejects.toThrow("Assessment not found.");
            }
        );

        // Learner-specific results

        test("filters results by learner ID", async () => {
            const first = await createAttempt();

            const second =
                await createAttempt(secondLearnerId);

            signInAsTrainer();

            expect(
                await assessmentMock.getLearnerAssessmentResults(
                    1,
                    learnerId
                )
            ).toEqual([first.attempt]);

            expect(
                await assessmentMock.getLearnerAssessmentResults(
                    1,
                    secondLearnerId
                )
            ).toEqual([second.attempt]);
        });

        test("returns empty results for a learner without attempts", async () => {
            await createAttempt();

            signInAsTrainer();

            expect(
                await assessmentMock.getLearnerAssessmentResults(
                    1,
                    999
                )
            ).toEqual([]);
        });

        test("filters learner results by assessment ID", async () => {
            const { assessment, answers } =
                await createSecondAssessment();

            const first = await createAttempt();

            const second =
                await assessmentMock.submitAssessment(
                    assessment.id,
                    answers
                );

            signInAsTrainer();

            expect(
                await assessmentMock.getLearnerAssessmentResults(
                    1,
                    learnerId
                )
            ).toEqual([first.attempt]);

            expect(
                await assessmentMock.getLearnerAssessmentResults(
                    assessment.id,
                    learnerId
                )
            ).toEqual([second.attempt]);
        });

        test("returns learner retakes in newest-first order", async () => {
            const first = await createAttempt();

            const second =
                await assessmentMock.submitAssessment(
                    1,
                    correctAnswers()
                );

            signInAsTrainer();

            expect(
                await assessmentMock.getLearnerAssessmentResults(
                    1,
                    learnerId
                )
            ).toEqual([
                second.attempt,
                first.attempt
            ]);
        });

        // Detailed results

        test("returns complete graded attempt details", async () => {
            const result = await createAttempt();

            signInAsTrainer();

            const details =
                await assessmentMock.getResultDetails(
                    result.attempt.id
                );

            expect(details).toEqual(result);
            expect(details.answers).toHaveLength(5);

            expect(details.answers[0]).toMatchObject({
                questionId: 1,
                selectedOptionId: 2,
                awardedPoints: 10
            });
        });

        test("rejects nonexistent attempt details", async () => {
            await expect(
                assessmentMock.getResultDetails(999)
            ).rejects.toThrow("Attempt not found.");
        });

        // Defensive copies

        test.each([
            ["getAssessmentResults", [1]],
            ["getLearnerAssessmentResults", [1, learnerId]]
        ])(
            "returns defensive copies from %s",
            async (method, args) => {
                const result = await createAttempt();

                signInAsTrainer();

                const results =
                    await assessmentMock[method](...args);

                results[0].score = 0;
                results[0].passed = false;
                results[0].learnerId = 999;
                results.length = 0;

                expect(
                    await assessmentMock[method](...args)
                ).toEqual([result.attempt]);
            }
        );

        test("returns defensive copies of detailed results", async () => {
            const result = await createAttempt();

            signInAsAdmin();

            const details =
                await assessmentMock.getResultDetails(
                    result.attempt.id
                );

            details.attempt.score = 0;
            details.attempt.passed = false;
            details.answers[0].awardedPoints = 0;
            details.answers.length = 0;

            expect(
                await assessmentMock.getResultDetails(
                    result.attempt.id
                )
            ).toEqual(result);
        });
    });
});
