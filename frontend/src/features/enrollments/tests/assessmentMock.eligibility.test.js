jest.mock("../../identity/services/session.js", () => ({
    loadSession: jest.fn()
}));

describe("assessmentMock — eligibility", () => {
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

    describe("learner access and eligibility", () => {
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

        test.each([
            ["getPublishedAssessments", courseId],
            ["getLearnerAssessment", 1]
        ])("rejects unauthenticated access to %s", async (
            method,
            id
        ) => {
            loadSession.mockReturnValue(null);

            await expect(
                assessmentMock[method](id)
            ).rejects.toThrow("Authentication required.");
        });

        test.each([
            ["getPublishedAssessments", courseId, ["TRAINER"]],
            ["getPublishedAssessments", courseId, ["ADMIN"]],
            ["getPublishedAssessments", courseId, []],
            ["getLearnerAssessment", 1, ["TRAINER"]],
            ["getLearnerAssessment", 1, ["ADMIN"]],
            ["getLearnerAssessment", 1, []]
        ])("rejects %s without learner role: %j %j", async (
            method,
            id,
            roles
        ) => {
            await enrollLearner();

            loadSession.mockReturnValue({
                user: {
                    id: learnerId,
                    roles
                }
            });

            await expect(
                assessmentMock[method](id)
            ).rejects.toThrow(
                "An active learner account is required."
            );
        });

        test.each([
            ["getPublishedAssessments", courseId],
            ["getLearnerAssessment", 1]
        ])("rejects %s without enrollment", async (
            method,
            id
        ) => {
            signInAsLearner();

            await expect(
                assessmentMock[method](id)
            ).rejects.toThrow(
                "You must enroll in this course first."
            );
        });

        test.each([
            ["getPublishedAssessments", courseId],
            ["getLearnerAssessment", 1]
        ])("rejects %s after enrollment cancellation", async (
            method,
            id
        ) => {
            const enrollment = await enrollLearner();

            await enrollmentMock.cancelEnrollment(enrollment.id);

            await expect(
                assessmentMock[method](id)
            ).rejects.toThrow(
                "You must enroll in this course first."
            );
        });

        test("restores assessment access after re-enrollment", async () => {
            const enrollment = await enrollLearner();

            await enrollmentMock.cancelEnrollment(enrollment.id);

            await enrollmentMock.enroll(courseId);

            const detail =
                await assessmentMock.getLearnerAssessment(1);

            expect(detail.assessment.id).toBe(1);
        });

        test("does not use another learner's enrollment", async () => {
            await enrollLearner();

            signInAsLearner(learnerId + 1);

            await expect(
                assessmentMock.getLearnerAssessment(1)
            ).rejects.toThrow(
                "You must enroll in this course first."
            );
        });

        test("does not use enrollment in an unrelated course", async () => {
            signInAsLearner();

            await enrollmentMock.enroll(102);

            await expect(
                assessmentMock.getLearnerAssessment(1)
            ).rejects.toThrow(
                "You must enroll in this course first."
            );
        });

        test("allows a multi-role learner", async () => {
            await enrollLearner();

            loadSession.mockReturnValue({
                user: {
                    id: learnerId,
                    roles: ["TRAINER", "LEARNER"]
                }
            });

            const detail =
                await assessmentMock.getLearnerAssessment(1);

            expect(detail.assessment.id).toBe(1);
        });

        test("returns published assessments for an enrolled course", async () => {
            await enrollLearner();

            const published =
                await assessmentMock.getPublishedAssessments(courseId);

            expect(published).toHaveLength(1);

            expect(published[0]).toMatchObject({
                id: 1,
                courseId,
                status: "PUBLISHED"
            });
        });

        test("returns an empty list when the enrolled course has no assessments", async () => {
            signInAsLearner();

            await enrollmentMock.enroll(103);

            const published =
                await assessmentMock.getPublishedAssessments(103);

            expect(published).toEqual([]);
        });

        test("excludes draft and deleted assessments from learner discovery", async () => {
            await assessmentMock.createAssessment(
                courseId,
                assessmentData
            );

            const deleted =
                await assessmentMock.createAssessment(
                    courseId,
                    assessmentData
                );

            await assessmentMock.deleteAssessment(deleted.id);

            await enrollLearner();

            const published =
                await assessmentMock.getPublishedAssessments(courseId);

            expect(published.map(item => item.id)).toEqual([1]);
        });

        test("excludes closed assessments from learner discovery", async () => {
            await assessmentMock.closeAssessment(1);

            await enrollLearner();

            const published =
                await assessmentMock.getPublishedAssessments(courseId);

            expect(published).toEqual([]);
        });

        test("rejects direct access to a draft assessment", async () => {
            const draft =
                await assessmentMock.createAssessment(
                    courseId,
                    assessmentData
                );

            await enrollLearner();

            await expect(
                assessmentMock.getLearnerAssessment(draft.id)
            ).rejects.toThrow("Assessment not found.");
        });

        test("rejects direct access to a closed assessment", async () => {
            await assessmentMock.closeAssessment(1);

            await enrollLearner();

            await expect(
                assessmentMock.getLearnerAssessment(1)
            ).rejects.toThrow("Assessment not found.");
        });

        test("rejects direct access to a deleted assessment", async () => {
            const draft =
                await assessmentMock.createAssessment(
                    courseId,
                    assessmentData
                );

            await assessmentMock.deleteAssessment(draft.id);

            await enrollLearner();

            await expect(
                assessmentMock.getLearnerAssessment(draft.id)
            ).rejects.toThrow("Assessment not found.");
        });

        test("rejects direct access to a nonexistent assessment", async () => {
            await enrollLearner();

            await expect(
                assessmentMock.getLearnerAssessment(999)
            ).rejects.toThrow("Assessment not found.");
        });

        test("returns the learner assessment and its questions", async () => {
            await enrollLearner();

            const detail =
                await assessmentMock.getLearnerAssessment(1);

            expect(detail.assessment).toMatchObject({
                id: 1,
                courseId,
                status: "PUBLISHED",
                passingPercentage: 70
            });

            expect(detail.questions).toHaveLength(5);

            expect(detail.questions[0].options).toHaveLength(4);
        });

        test("never exposes correct-answer flags to learners", async () => {
            await enrollLearner();

            const detail =
                await assessmentMock.getLearnerAssessment(1);

            for (const question of detail.questions) {
                for (const option of question.options) {
                    expect(option).not.toHaveProperty("correct");

                    expect(Object.keys(option).sort()).toEqual([
                        "displayOrder",
                        "id",
                        "optionText"
                    ]);
                }
            }
        });

        test("returns defensive copies of published assessments", async () => {
            await enrollLearner();

            const published =
                await assessmentMock.getPublishedAssessments(courseId);

            published[0].title = "Modified externally";
            published[0].status = "CLOSED";
            published.length = 0;

            const fresh =
                await assessmentMock.getPublishedAssessments(courseId);

            expect(fresh).toHaveLength(1);

            expect(fresh[0]).toMatchObject({
                title: "Java Fundamentals Quiz",
                status: "PUBLISHED"
            });
        });

        test("returns defensive copies of learner assessment details", async () => {
            await enrollLearner();

            const original =
                await assessmentMock.getLearnerAssessment(1);

            const expected =
                await assessmentMock.getLearnerAssessment(1);

            original.assessment.title = "Modified externally";

            original.questions[0].questionText = "Modified question";

            original.questions[0].options[0].optionText =
                "Modified option";

            original.questions[0].options.length = 0;
            original.questions.length = 0;

            const fresh =
                await assessmentMock.getLearnerAssessment(1);

            expect(fresh).toEqual(expected);
        });
    });

});
