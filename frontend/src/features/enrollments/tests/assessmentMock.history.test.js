jest.mock("../../identity/services/session.js", () => ({
    loadSession: jest.fn()
}));

describe("assessmentMock — history", () => {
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

    describe("learner attempt history", () => {
        const learnerId = 10;

        function signInAsLearner(id = learnerId) {
            loadSession.mockReturnValue({
                user: {
                    id,
                    roles: ["LEARNER"]
                }
            });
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
            signInAsLearner(id);

            await enrollmentMock.enroll(courseId);

            return assessmentMock.submitAssessment(
                1,
                correctAnswers()
            );
        }

        const historyMethods = [
            ["getAssessmentAttempts", [1]],
            ["getMyAttempts", []],
            ["getAttemptDetails", [1]]
        ];

        // Authentication and authorization

        test.each(historyMethods)(
            "rejects unauthenticated access to %s",
            async (method, args) => {
                loadSession.mockReturnValue(null);

                await expect(
                    assessmentMock[method](...args)
                ).rejects.toThrow("Authentication required.");
            }
        );

        test.each(
            historyMethods.flatMap(([method, args]) =>
                ["TRAINER", "ADMIN"].map(role => [
                    method,
                    args,
                    role
                ])
            )
        )(
            "rejects unauthorized %s with arguments %j and role %s",
            async (method, args, role) => {
                await createAttempt();

                loadSession.mockReturnValue({
                    user: {
                        id: learnerId,
                        roles: [role]
                    }
                });

                await expect(
                    assessmentMock[method](...args)
                ).rejects.toThrow(
                    "An active learner account is required."
                );
            }
        );

        test("allows history access for a multi-role learner", async () => {
            await createAttempt();

            loadSession.mockReturnValue({
                user: {
                    id: learnerId,
                    roles: ["TRAINER", "LEARNER"]
                }
            });

            expect(
                await assessmentMock.getMyAttempts()
            ).toHaveLength(1);

            expect(
                await assessmentMock.getAssessmentAttempts(1)
            ).toHaveLength(1);

            expect(
                await assessmentMock.getAttemptDetails(1)
            ).toMatchObject({
                attempt: { id: 1, learnerId }
            });
        });

        // Empty history and retrieval

        test("returns empty history for a learner without attempts", async () => {
            signInAsLearner();

            expect(
                await assessmentMock.getMyAttempts()
            ).toEqual([]);

            expect(
                await assessmentMock.getAssessmentAttempts(1)
            ).toEqual([]);
        });

        test("returns the submitted attempt summary", async () => {
            const result = await createAttempt();

            expect(
                await assessmentMock.getMyAttempts()
            ).toEqual([result.attempt]);

            expect(
                await assessmentMock.getAssessmentAttempts(1)
            ).toEqual([result.attempt]);
        });

        test("returns complete attempt details", async () => {
            const result = await createAttempt();

            expect(
                await assessmentMock.getAttemptDetails(
                    result.attempt.id
                )
            ).toEqual(result);
        });

        test("rejects nonexistent attempt details", async () => {
            signInAsLearner();

            await expect(
                assessmentMock.getAttemptDetails(999)
            ).rejects.toThrow("Attempt not found.");
        });

        test("filters attempts by assessment ID", async () => {
            await createAttempt();

            expect(
                await assessmentMock.getAssessmentAttempts(999)
            ).toEqual([]);

            expect(
                await assessmentMock.getAssessmentAttempts(1)
            ).toHaveLength(1);
        });

        // Ownership and isolation

        test("isolates attempt history between learners", async () => {
            const first = await createAttempt(learnerId);

            const second = await createAttempt(learnerId + 1);

            expect(
                await assessmentMock.getMyAttempts()
            ).toEqual([second.attempt]);

            expect(
                await assessmentMock.getAssessmentAttempts(1)
            ).toEqual([second.attempt]);

            signInAsLearner(learnerId);

            expect(
                await assessmentMock.getMyAttempts()
            ).toEqual([first.attempt]);

            expect(
                await assessmentMock.getAssessmentAttempts(1)
            ).toEqual([first.attempt]);
        });

        test("rejects access to another learner's attempt details", async () => {
            const result = await createAttempt();

            signInAsLearner(learnerId + 1);

            await expect(
                assessmentMock.getAttemptDetails(
                    result.attempt.id
                )
            ).rejects.toThrow("Attempt not found.");
        });

        // Ordering and historical preservation

        test("returns attempts newest first", async () => {
            const first = await createAttempt();

            const second =
                await assessmentMock.submitAssessment(
                    1,
                    correctAnswers()
                );

            const third =
                await assessmentMock.submitAssessment(
                    1,
                    correctAnswers()
                );

            const expected = [
                third.attempt,
                second.attempt,
                first.attempt
            ];

            expect(
                await assessmentMock.getMyAttempts()
            ).toEqual(expected);

            expect(
                await assessmentMock.getAssessmentAttempts(1)
            ).toEqual(expected);
        });

        test("preserves attempt history after enrollment cancellation", async () => {
            const result = await createAttempt();

            await enrollmentMock.cancelEnrollment(
                result.attempt.enrollmentId
            );

            expect(
                await assessmentMock.getMyAttempts()
            ).toEqual([result.attempt]);

            expect(
                await assessmentMock.getAssessmentAttempts(1)
            ).toEqual([result.attempt]);

            expect(
                await assessmentMock.getAttemptDetails(
                    result.attempt.id
                )
            ).toEqual(result);
        });

        test("preserves attempt history after assessment closure", async () => {
            const result = await createAttempt();

            loadSession.mockReturnValue({
                user: {
                    id: trainerId,
                    roles: ["TRAINER"]
                }
            });

            await assessmentMock.closeAssessment(1);

            signInAsLearner();

            expect(
                await assessmentMock.getMyAttempts()
            ).toEqual([result.attempt]);

            expect(
                await assessmentMock.getAssessmentAttempts(1)
            ).toEqual([result.attempt]);

            expect(
                await assessmentMock.getAttemptDetails(
                    result.attempt.id
                )
            ).toEqual(result);
        });

        // Defensive copies

        test.each([
            ["getMyAttempts", []],
            ["getAssessmentAttempts", [1]]
        ])(
            "returns defensive copies from %s",
            async (method, args) => {
                const result = await createAttempt();

                const history =
                    await assessmentMock[method](...args);

                history[0].score = 0;
                history[0].passed = false;
                history[0].learnerId = 999;
                history.length = 0;

                expect(
                    await assessmentMock[method](...args)
                ).toEqual([result.attempt]);
            }
        );

        test("returns defensive copies of attempt details and answers", async () => {
            const result = await createAttempt();

            const details =
                await assessmentMock.getAttemptDetails(
                    result.attempt.id
                );

            details.attempt.score = 0;
            details.attempt.passed = false;
            details.answers[0].awardedPoints = 0;
            details.answers[0].selectedOptionId = 999;
            details.answers.length = 0;

            expect(
                await assessmentMock.getAttemptDetails(
                    result.attempt.id
                )
            ).toEqual(result);
        });
    });

});
