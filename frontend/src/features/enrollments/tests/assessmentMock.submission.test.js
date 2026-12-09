jest.mock("../../identity/services/session.js", () => ({
    loadSession: jest.fn()
}));

describe("assessmentMock — submission", () => {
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

    describe("assessment submission and scoring", () => {
        const learnerId = 10;

        function signInAsLearner(id = learnerId) {
            loadSession.mockReturnValue({
                user: {
                    id,
                    roles: ["LEARNER"]
                }
            });
        }

        async function enrollLearner() {
            signInAsLearner();

            return enrollmentMock.enroll(courseId);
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

        function incorrectAnswers() {
            return [
                { questionId: 1, selectedOptionId: 1 },
                { questionId: 2, selectedOptionId: 5 },
                { questionId: 3, selectedOptionId: 9 },
                { questionId: 4, selectedOptionId: 14 },
                { questionId: 5, selectedOptionId: 19 }
            ];
        }

        async function createWeightedAssessment(
            passingPercentage = 70
        ) {
            const assessment =
                await assessmentMock.createAssessment(
                    courseId,
                    {
                        ...assessmentData,
                        passingPercentage
                    }
                );

            const answers = [];

            for (const [index, points] of [7, 3].entries()) {
                const question =
                    await assessmentMock.addQuestion(
                        assessment.id,
                        {
                            questionText: `Question ${index + 1}`,
                            points,
                            displayOrder: index + 1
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

                const incorrect =
                    await assessmentMock.addOption(
                        question.id,
                        {
                            optionText: "Incorrect answer",
                            correct: false,
                            displayOrder: 2
                        }
                    );

                answers.push({
                    questionId: question.id,
                    selectedOptionId:
                        index === 0 ? correct.id : incorrect.id
                });
            }

            await assessmentMock.publishAssessment(
                assessment.id
            );

            return { assessment, answers };
        }

        // Authentication and eligibility

        test("rejects unauthenticated submissions", async () => {
            loadSession.mockReturnValue(null);

            await expect(
                assessmentMock.submitAssessment(
                    1,
                    correctAnswers()
                )
            ).rejects.toThrow("Authentication required.");
        });

        test.each([
            ["TRAINER"],
            ["ADMIN"]
        ])("rejects submission without learner role: %s", async role => {
            await enrollLearner();

            loadSession.mockReturnValue({
                user: {
                    id: learnerId,
                    roles: [role]
                }
            });

            await expect(
                assessmentMock.submitAssessment(
                    1,
                    correctAnswers()
                )
            ).rejects.toThrow(
                "An active learner account is required."
            );
        });

        test("rejects submission without enrollment", async () => {
            signInAsLearner();

            await expect(
                assessmentMock.submitAssessment(
                    1,
                    correctAnswers()
                )
            ).rejects.toThrow(
                "You must enroll in this course first."
            );
        });

        test("rejects submission after enrollment cancellation", async () => {
            const enrollment = await enrollLearner();

            await enrollmentMock.cancelEnrollment(
                enrollment.id
            );

            await expect(
                assessmentMock.submitAssessment(
                    1,
                    correctAnswers()
                )
            ).rejects.toThrow(
                "You must enroll in this course first."
            );
        });

        test("rejects submission to a nonexistent assessment", async () => {
            await enrollLearner();

            await expect(
                assessmentMock.submitAssessment(
                    999,
                    correctAnswers()
                )
            ).rejects.toThrow("Assessment not found.");
        });

        test("rejects submission to a draft assessment", async () => {
            const draft =
                await assessmentMock.createAssessment(
                    courseId,
                    assessmentData
                );

            await enrollLearner();

            await expect(
                assessmentMock.submitAssessment(
                    draft.id,
                    correctAnswers()
                )
            ).rejects.toThrow("Assessment not found.");
        });

        test("rejects submission to a closed assessment", async () => {
            await assessmentMock.closeAssessment(1);

            await enrollLearner();

            await expect(
                assessmentMock.submitAssessment(
                    1,
                    correctAnswers()
                )
            ).rejects.toThrow("Assessment not found.");
        });

        // Request validation

        test.each([
            null,
            undefined,
            {},
            "invalid",
            []
        ])("rejects an invalid answer collection: %j", async answers => {
            await enrollLearner();

            await expect(
                assessmentMock.submitAssessment(1, answers)
            ).rejects.toThrow(
                "At least one answer is required."
            );
        });

        test.each([
            null,
            undefined
        ])("rejects a missing answer entry: %j", async entry => {
            await enrollLearner();

            const answers = correctAnswers();
            answers[4] = entry;

            await expect(
                assessmentMock.submitAssessment(1, answers)
            ).rejects.toThrow("Answer cannot be null.");
        });

        test.each([
            null,
            undefined,
            0,
            -1,
            1.5,
            "1",
            NaN,
            Infinity
        ])("rejects invalid question ID: %j", async questionId => {
            await enrollLearner();

            const answers = correctAnswers();
            answers[0].questionId = questionId;

            await expect(
                assessmentMock.submitAssessment(1, answers)
            ).rejects.toThrow(
                "A valid question ID is required."
            );
        });

        test.each([
            null,
            undefined,
            0,
            -1,
            1.5,
            "2",
            NaN,
            Infinity
        ])("rejects invalid selected option ID: %j", async selectedOptionId => {
            await enrollLearner();

            const answers = correctAnswers();
            answers[0].selectedOptionId = selectedOptionId;

            await expect(
                assessmentMock.submitAssessment(1, answers)
            ).rejects.toThrow(
                "A valid selected option ID is required."
            );
        });

        test("rejects incomplete submissions", async () => {
            await enrollLearner();

            const answers = correctAnswers().slice(0, 4);

            await expect(
                assessmentMock.submitAssessment(1, answers)
            ).rejects.toThrow(
                "Answer every question before submitting."
            );
        });

        test("rejects duplicate question answers", async () => {
            await enrollLearner();

            const answers = correctAnswers();
            answers[4] = { ...answers[0] };

            await expect(
                assessmentMock.submitAssessment(1, answers)
            ).rejects.toThrow(
                "Answer every question before submitting."
            );
        });

        test("rejects questions outside the assessment", async () => {
            await enrollLearner();

            const answers = correctAnswers();
            answers[4].questionId = 999;

            await expect(
                assessmentMock.submitAssessment(1, answers)
            ).rejects.toThrow("Invalid answer selection.");
        });

        test("rejects nonexistent options", async () => {
            await enrollLearner();

            const answers = correctAnswers();
            answers[4].selectedOptionId = 999;

            await expect(
                assessmentMock.submitAssessment(1, answers)
            ).rejects.toThrow("Invalid answer selection.");
        });

        test("rejects an option belonging to another question", async () => {
            await enrollLearner();

            const answers = correctAnswers();
            answers[0].selectedOptionId = 7;

            await expect(
                assessmentMock.submitAssessment(1, answers)
            ).rejects.toThrow("Invalid answer selection.");
        });

        // Scoring and result structure

        test("awards full points for every correct answer", async () => {
            const enrollment = await enrollLearner();

            const result =
                await assessmentMock.submitAssessment(
                    1,
                    correctAnswers()
                );

            expect(result.attempt).toEqual({
                id: 1,
                assessmentId: 1,
                enrollmentId: enrollment.id,
                learnerId,
                score: 50,
                maxScore: 50,
                percentage: 100,
                passed: true,
                submittedAt: expect.any(String)
            });

            expect(
                Number.isNaN(
                    Date.parse(result.attempt.submittedAt)
                )
            ).toBe(false);

            expect(result.answers).toHaveLength(5);

            expect(result.answers[0]).toEqual({
                id: 1,
                questionId: 1,
                selectedOptionId: 2,
                awardedPoints: 10
            });

            expect(
                result.answers.every(
                    answer => answer.awardedPoints === 10
                )
            ).toBe(true);
        });

        test("awards zero points for incorrect answers", async () => {
            await enrollLearner();

            const result =
                await assessmentMock.submitAssessment(
                    1,
                    incorrectAnswers()
                );

            expect(result.attempt).toMatchObject({
                score: 0,
                maxScore: 50,
                percentage: 0,
                passed: false
            });

            expect(
                result.answers.every(
                    answer => answer.awardedPoints === 0
                )
            ).toBe(true);
        });

        test.each([
            [3, 30, 60, false],
            [4, 40, 80, true]
        ])("scores %i correct answers accurately", async (
            correctCount,
            score,
            percentage,
            passed
        ) => {
            await enrollLearner();

            const correct = correctAnswers();
            const incorrect = incorrectAnswers();

            const answers = correct.map(
                (answer, index) =>
                    index < correctCount
                        ? answer
                        : incorrect[index]
            );

            const result =
                await assessmentMock.submitAssessment(
                    1,
                    answers
                );

            expect(result.attempt).toMatchObject({
                score,
                maxScore: 50,
                percentage,
                passed
            });
        });

        test.each([
            [69, true],
            [70, true],
            [71, false]
        ])("applies weighted scoring with a %i%% passing threshold", async (
            passingPercentage,
            passed
        ) => {
            const { assessment, answers } =
                await createWeightedAssessment(
                    passingPercentage
                );

            await enrollLearner();

            const result =
                await assessmentMock.submitAssessment(
                    assessment.id,
                    answers
                );

            expect(result.attempt).toMatchObject({
                score: 7,
                maxScore: 10,
                percentage: 70,
                passed
            });

            expect(
                result.answers.map(
                    answer => answer.awardedPoints
                )
            ).toEqual([7, 0]);
        });

        test("allows repeated attempts with independent scores and IDs", async () => {
            await enrollLearner();

            const first =
                await assessmentMock.submitAssessment(
                    1,
                    incorrectAnswers()
                );

            const second =
                await assessmentMock.submitAssessment(
                    1,
                    correctAnswers()
                );

            expect(first.attempt).toMatchObject({
                id: 1,
                score: 0,
                passed: false
            });

            expect(second.attempt).toMatchObject({
                id: 2,
                score: 50,
                passed: true
            });

            expect(
                second.answers.map(answer => answer.id)
            ).toEqual([6, 7, 8, 9, 10]);
        });

        test("processes answers in question display order", async () => {
            await enrollLearner();

            const result =
                await assessmentMock.submitAssessment(
                    1,
                    correctAnswers().reverse()
                );

            expect(
                result.answers.map(answer => answer.questionId)
            ).toEqual([1, 2, 3, 4, 5]);
        });

        // Atomicity and defensive copies

        test("does not persist an invalid submission", async () => {
            await enrollLearner();

            const answers = correctAnswers();
            answers[4].selectedOptionId = 999;

            await expect(
                assessmentMock.submitAssessment(1, answers)
            ).rejects.toThrow("Invalid answer selection.");

            expect(
                await assessmentMock.getMyAttempts()
            ).toEqual([]);
        });

        test("does not consume attempt or answer IDs after failed validation", async () => {
            await enrollLearner();

            const invalid = correctAnswers();
            invalid[4].selectedOptionId = 999;

            await expect(
                assessmentMock.submitAssessment(1, invalid)
            ).rejects.toThrow("Invalid answer selection.");

            const result =
                await assessmentMock.submitAssessment(
                    1,
                    correctAnswers()
                );

            expect(result.attempt.id).toBe(1);

            expect(
                result.answers.map(answer => answer.id)
            ).toEqual([1, 2, 3, 4, 5]);
        });

        test("returns a defensive copy of the submitted result", async () => {
            await enrollLearner();

            const result =
                await assessmentMock.submitAssessment(
                    1,
                    correctAnswers()
                );

            result.attempt.score = 0;
            result.attempt.passed = false;
            result.answers[0].awardedPoints = 0;
            result.answers.length = 0;

            const stored =
                await assessmentMock.getAttemptDetails(1);

            expect(stored.attempt.score).toBe(50);
            expect(stored.attempt.passed).toBe(true);
            expect(stored.answers).toHaveLength(5);
            expect(stored.answers[0].awardedPoints).toBe(10);
        });

        test("does not retain references to submitted answer objects", async () => {
            await enrollLearner();

            const answers = correctAnswers();

            await assessmentMock.submitAssessment(1, answers);

            answers[0].selectedOptionId = 999;
            answers.length = 0;

            const stored =
                await assessmentMock.getAttemptDetails(1);

            expect(stored.answers).toHaveLength(5);
            expect(stored.answers[0].selectedOptionId).toBe(2);
        });
    });

});
