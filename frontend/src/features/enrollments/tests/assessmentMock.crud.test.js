jest.mock("../../identity/services/session.js", () => ({
    loadSession: jest.fn()
}));

describe("assessmentMock — crud", () => {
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

    test("creates a draft assessment for the specified course", async () => {
        const assessment = await assessmentMock.createAssessment(
            courseId,
            assessmentData
        );

        expect(assessment).toEqual({
            id: 2,
            courseId,
            title: assessmentData.title,
            description: assessmentData.description,
            passingPercentage: 75,
            status: "DRAFT"
        });
    });

    test("generates unique IDs for newly created assessments", async () => {
        const first = await assessmentMock.createAssessment(
            courseId,
            assessmentData
        );

        const second = await assessmentMock.createAssessment(
            courseId,
            assessmentData
        );

        expect(first.id).toBe(2);
        expect(second.id).toBe(3);
    });

    test("initializes a new assessment without questions", async () => {
        const created = await assessmentMock.createAssessment(
            courseId,
            assessmentData
        );

        const details = await assessmentMock.getAssessment(
            created.id
        );

        expect(details).toEqual({
            assessment: created,
            questions: []
        });
    });

    test("retrieves the seeded Java Fundamentals assessment", async () => {
        const details = await assessmentMock.getAssessment(1);

        expect(details.assessment).toMatchObject({
            id: 1,
            courseId: 101,
            title: "Java Fundamentals Quiz",
            status: "PUBLISHED",
            passingPercentage: 70
        });

        expect(details.questions).toHaveLength(5);
    });

    test("includes correct answer information in trainer assessment details", async () => {
        const details = await assessmentMock.getAssessment(1);

        const firstQuestion = details.questions[0];

        expect(firstQuestion.options).toHaveLength(4);

        const correctOptions = firstQuestion.options.filter(
            option => option.correct
        );

        expect(correctOptions).toHaveLength(1);
        expect(correctOptions[0].optionText).toBe("extends");
    });

    test("lists assessments belonging to the specified course", async () => {
        const created = await assessmentMock.createAssessment(
            courseId,
            assessmentData
        );

        const assessments = await assessmentMock.getCourseAssessments(
            courseId
        );

        expect(assessments).toHaveLength(2);

        expect(assessments).toEqual(
            expect.arrayContaining([
                expect.objectContaining({ id: 1 }),
                created
            ])
        );
    });

    test("excludes assessments belonging to other courses", async () => {
        const created = await assessmentMock.createAssessment(
            102,
            assessmentData
        );

        const assessments = await assessmentMock.getCourseAssessments(
            102
        );

        expect(assessments).toEqual([created]);
    });

    test("returns an empty list for a course without assessments", async () => {
        await expect(
            assessmentMock.getCourseAssessments(103)
        ).resolves.toEqual([]);
    });

    test("rejects retrieval of a nonexistent assessment", async () => {
        await expect(
            assessmentMock.getAssessment(999)
        ).rejects.toThrow("Assessment not found.");
    });

    test("allows assessment creation by a user with multiple roles including trainer", async () => {
        loadSession.mockReturnValue({
            user: {
                id: trainerId,
                roles: ["LEARNER", "TRAINER"]
            }
        });

        const assessment = await assessmentMock.createAssessment(
            courseId,
            assessmentData
        );

        expect(assessment.status).toBe("DRAFT");
    });

    test.each([
        ["createAssessment", [courseId, assessmentData]],
        ["getCourseAssessments", [courseId]],
        ["getAssessment", [1]]
    ])("rejects learner access to %s", async (method, args) => {
        loadSession.mockReturnValue({
            user: {
                id: 1,
                roles: ["LEARNER"]
            }
        });

        await expect(
            assessmentMock[method](...args)
        ).rejects.toThrow("Trainer access required.");
    });

    test.each([
        ["createAssessment", [courseId, assessmentData]],
        ["getCourseAssessments", [courseId]],
        ["getAssessment", [1]]
    ])("rejects unauthenticated access to %s", async (method, args) => {
        loadSession.mockReturnValue(null);

        await expect(
            assessmentMock[method](...args)
        ).rejects.toThrow("Trainer access required.");
    });

    test.each([
        0,
        -1,
        null,
        undefined,
        1.5
    ])("rejects assessment creation with invalid course ID: %s", async (invalidCourseId) => {
        await expect(
            assessmentMock.createAssessment(
                invalidCourseId,
                assessmentData
            )
        ).rejects.toThrow("A valid course ID is required.");
    });

    test.each([
        "",
        "   ",
        null,
        undefined,
        123
    ])("rejects assessment creation with invalid title: %s", async (invalidTitle) => {
        await expect(
            assessmentMock.createAssessment(courseId, {
                ...assessmentData,
                title: invalidTitle
            })
        ).rejects.toThrow("Assessment title is required.");
    });

    test("rejects assessment titles longer than 255 characters", async () => {
        await expect(
            assessmentMock.createAssessment(courseId, {
                ...assessmentData,
                title: "A".repeat(256)
            })
        ).rejects.toThrow(
            "Assessment title must not exceed 255 characters."
        );
    });

    test("accepts an assessment title of exactly 255 characters", async () => {
        const title = "A".repeat(255);

        const created = await assessmentMock.createAssessment(
            courseId,
            {
                ...assessmentData,
                title
            }
        );

        expect(created.title).toBe(title);
    });

    test("trims leading and trailing whitespace from assessment titles", async () => {
        const created = await assessmentMock.createAssessment(
            courseId,
            {
                ...assessmentData,
                title: "   Practice Assessment   "
            }
        );

        expect(created.title).toBe("Practice Assessment");
    });

    test.each([
        -1,
        101,
        null,
        undefined,
        NaN,
        Infinity,
        "75"
    ])("rejects invalid passing percentage: %s", async (invalidPercentage) => {
        await expect(
            assessmentMock.createAssessment(courseId, {
                ...assessmentData,
                passingPercentage: invalidPercentage
            })
        ).rejects.toThrow(
            "Passing percentage must be a number between 0 and 100."
        );
    });

    test.each([
        0,
        50,
        100
    ])("accepts a valid passing percentage of %s", async (percentage) => {
        const created = await assessmentMock.createAssessment(
            courseId,
            {
                ...assessmentData,
                passingPercentage: percentage
            }
        );

        expect(created.passingPercentage).toBe(percentage);
    });

    test("rejects fractional passing percentages on create and update", async () => {
        const created = await assessmentMock.createAssessment(courseId, assessmentData);
        const fractional = { ...assessmentData, passingPercentage: 75.5 };
        await expect(assessmentMock.createAssessment(courseId, fractional))
            .rejects.toThrow("Passing percentage must be a whole number.");
        await expect(assessmentMock.updateAssessment(created.id, fractional))
            .rejects.toThrow("Passing percentage must be a whole number.");
        expect((await assessmentMock.getAssessment(created.id)).assessment.passingPercentage).toBe(75);
        expect(await assessmentMock.getCourseAssessments(courseId)).toHaveLength(2);
    });

    test("does not persist an assessment when validation fails", async () => {
        await expect(
            assessmentMock.createAssessment(courseId, {
                ...assessmentData,
                title: ""
            })
        ).rejects.toThrow();

        const assessments = await assessmentMock.getCourseAssessments(
            courseId
        );

        expect(assessments).toHaveLength(1);
        expect(assessments[0].id).toBe(1);
    });

    test("does not consume an assessment ID when validation fails", async () => {
        await expect(
            assessmentMock.createAssessment(courseId, {
                ...assessmentData,
                passingPercentage: 101
            })
        ).rejects.toThrow();

        const created = await assessmentMock.createAssessment(
            courseId,
            assessmentData
        );

        expect(created.id).toBe(2);
    });

    test("updates the editable fields of a draft assessment", async () => {
        const created = await assessmentMock.createAssessment(
            courseId,
            assessmentData
        );

        const updatedData = {
            title: "Updated Assessment",
            description: "Updated description.",
            passingPercentage: 85
        };

        const updated = await assessmentMock.updateAssessment(
            created.id,
            updatedData
        );

        expect(updated).toEqual({
            ...created,
            ...updatedData
        });

        const details = await assessmentMock.getAssessment(
            created.id
        );

        expect(details.assessment).toEqual(updated);
    });

    test("preserves immutable assessment fields during an update", async () => {
        const created = await assessmentMock.createAssessment(
            courseId,
            assessmentData
        );

        const updated = await assessmentMock.updateAssessment(
            created.id,
            {
                ...assessmentData,
                title: "Updated Assessment",
                id: 999,
                courseId: 102,
                status: "PUBLISHED"
            }
        );

        expect(updated.id).toBe(created.id);
        expect(updated.courseId).toBe(created.courseId);
        expect(updated.status).toBe("DRAFT");
        expect(updated.title).toBe("Updated Assessment");
    });

    test("rejects updates to a nonexistent assessment", async () => {
        await expect(
            assessmentMock.updateAssessment(999, assessmentData)
        ).rejects.toThrow("Assessment not found.");
    });

    test("rejects updates to a published assessment", async () => {
        await expect(
            assessmentMock.updateAssessment(1, assessmentData)
        ).rejects.toThrow(
            "Only draft assessments can be modified."
        );
    });

    test("rejects updates to a closed assessment", async () => {
        await assessmentMock.closeAssessment(1);

        await expect(
            assessmentMock.updateAssessment(1, assessmentData)
        ).rejects.toThrow(
            "Only draft assessments can be modified."
        );
    });

    test("rejects assessment updates by a learner", async () => {
        const created = await assessmentMock.createAssessment(
            courseId,
            assessmentData
        );

        loadSession.mockReturnValue({
            user: {
                id: 1,
                roles: ["LEARNER"]
            }
        });

        await expect(
            assessmentMock.updateAssessment(
                created.id,
                assessmentData
            )
        ).rejects.toThrow("Trainer access required.");
    });

    test("rejects unauthenticated assessment updates", async () => {
        const created = await assessmentMock.createAssessment(
            courseId,
            assessmentData
        );

        loadSession.mockReturnValue(null);

        await expect(
            assessmentMock.updateAssessment(
                created.id,
                assessmentData
            )
        ).rejects.toThrow("Trainer access required.");
    });

    test("rejects assessment updates with a blank title", async () => {
        const created = await assessmentMock.createAssessment(
            courseId,
            assessmentData
        );

        await expect(
            assessmentMock.updateAssessment(created.id, {
                ...assessmentData,
                title: "   "
            })
        ).rejects.toThrow("Assessment title is required.");
    });

    test("rejects assessment updates with titles exceeding 255 characters", async () => {
        const created = await assessmentMock.createAssessment(
            courseId,
            assessmentData
        );

        await expect(
            assessmentMock.updateAssessment(created.id, {
                ...assessmentData,
                title: "A".repeat(256)
            })
        ).rejects.toThrow(
            "Assessment title must not exceed 255 characters."
        );
    });

    test("rejects assessment updates with invalid passing percentages", async () => {
        const created = await assessmentMock.createAssessment(
            courseId,
            assessmentData
        );

        await expect(
            assessmentMock.updateAssessment(created.id, {
                ...assessmentData,
                passingPercentage: 101
            })
        ).rejects.toThrow(
            "Passing percentage must be a number between 0 and 100."
        );
    });

    test("trims whitespace from updated assessment titles", async () => {
        const created = await assessmentMock.createAssessment(
            courseId,
            assessmentData
        );

        const updated = await assessmentMock.updateAssessment(
            created.id,
            {
                ...assessmentData,
                title: "   Updated Assessment   "
            }
        );

        expect(updated.title).toBe("Updated Assessment");
    });

    test("preserves the original assessment when an update fails validation", async () => {
        const created = await assessmentMock.createAssessment(
            courseId,
            assessmentData
        );

        await expect(
            assessmentMock.updateAssessment(created.id, {
                title: "Changed Title",
                description: "Changed description.",
                passingPercentage: 101
            })
        ).rejects.toThrow();

        const details = await assessmentMock.getAssessment(
            created.id
        );

        expect(details.assessment).toEqual(created);
    });

    test("preserves existing questions when updating an assessment", async () => {
        const created = await assessmentMock.createAssessment(
            courseId,
            assessmentData
        );

        await assessmentMock.addQuestion(created.id, {
            questionText: "What is Java?",
            points: 10,
            displayOrder: 1
        });

        const before = await assessmentMock.getAssessment(
            created.id
        );

        await assessmentMock.updateAssessment(created.id, {
            ...assessmentData,
            title: "Updated Assessment"
        });

        const after = await assessmentMock.getAssessment(
            created.id
        );

        expect(before.questions).toHaveLength(1);
        expect(after.questions).toEqual(before.questions);
        expect(after.assessment.title).toBe("Updated Assessment");
    });

    test("returns a defensive copy after updating an assessment", async () => {
        const created = await assessmentMock.createAssessment(
            courseId,
            assessmentData
        );

        const updated = await assessmentMock.updateAssessment(
            created.id,
            {
                ...assessmentData,
                title: "Updated Assessment"
            }
        );

        updated.title = "Unauthorized Change";
        updated.status = "PUBLISHED";

        const details = await assessmentMock.getAssessment(
            created.id
        );

        expect(details.assessment.title).toBe("Updated Assessment");
        expect(details.assessment.status).toBe("DRAFT");
    });

    test("successfully deletes a draft assessment", async () => {
        const created = await assessmentMock.createAssessment(
            courseId,
            assessmentData
        );

        await expect(
            assessmentMock.deleteAssessment(created.id)
        ).resolves.toBeUndefined();
    });

    test("excludes deleted assessments from course assessment listings", async () => {
        const created = await assessmentMock.createAssessment(
            courseId,
            assessmentData
        );

        await assessmentMock.deleteAssessment(created.id);

        const assessments = await assessmentMock.getCourseAssessments(
            courseId
        );

        expect(assessments).toHaveLength(1);
        expect(assessments[0].id).toBe(1);

        expect(
            assessments.some(item => item.id === created.id)
        ).toBe(false);
    });

    test("rejects retrieval of a deleted assessment", async () => {
        const created = await assessmentMock.createAssessment(
            courseId,
            assessmentData
        );

        await assessmentMock.deleteAssessment(created.id);

        await expect(
            assessmentMock.getAssessment(created.id)
        ).rejects.toThrow("Assessment not found.");
    });

    test("rejects deletion of a nonexistent assessment", async () => {
        await expect(
            assessmentMock.deleteAssessment(999)
        ).rejects.toThrow("Assessment not found.");
    });

    test("rejects repeated deletion of the same assessment", async () => {
        const created = await assessmentMock.createAssessment(
            courseId,
            assessmentData
        );

        await assessmentMock.deleteAssessment(created.id);

        await expect(
            assessmentMock.deleteAssessment(created.id)
        ).rejects.toThrow("Assessment not found.");
    });

    test("rejects deletion of a published assessment", async () => {
        await expect(
            assessmentMock.deleteAssessment(1)
        ).rejects.toThrow(
            "Only draft assessments can be modified."
        );
    });

    test("rejects deletion of a closed assessment", async () => {
        await assessmentMock.closeAssessment(1);

        await expect(
            assessmentMock.deleteAssessment(1)
        ).rejects.toThrow(
            "Only draft assessments can be modified."
        );
    });

    test("rejects updates to a deleted assessment", async () => {
        const created = await assessmentMock.createAssessment(
            courseId,
            assessmentData
        );

        await assessmentMock.deleteAssessment(created.id);

        await expect(
            assessmentMock.updateAssessment(
                created.id,
                assessmentData
            )
        ).rejects.toThrow("Assessment not found.");
    });

    test.each([
        {
            user: {
                id: 1,
                roles: ["LEARNER"]
            }
        },
        {
            user: {
                id: 3,
                roles: ["ADMIN"]
            }
        },
        null
    ])("rejects unauthorized assessment deletion: %j", async (session) => {
        const created = await assessmentMock.createAssessment(
            courseId,
            assessmentData
        );

        loadSession.mockReturnValue(session);

        await expect(
            assessmentMock.deleteAssessment(created.id)
        ).rejects.toThrow("Trainer access required.");
    });

    test("allows assessment deletion by a user with the trainer role among multiple roles", async () => {
        const created = await assessmentMock.createAssessment(
            courseId,
            assessmentData
        );

        loadSession.mockReturnValue({
            user: {
                id: trainerId,
                roles: ["TRAINER", "LEARNER"]
            }
        });

        await expect(
            assessmentMock.deleteAssessment(created.id)
        ).resolves.toBeUndefined();
    });

    test("does not reuse the ID of a deleted assessment", async () => {
        const first = await assessmentMock.createAssessment(
            courseId,
            assessmentData
        );

        await assessmentMock.deleteAssessment(first.id);

        const second = await assessmentMock.createAssessment(
            courseId,
            assessmentData
        );

        expect(first.id).toBe(2);
        expect(second.id).toBe(3);
    });

    test("preserves unrelated assessments when deleting a draft", async () => {
        const first = await assessmentMock.createAssessment(
            courseId,
            assessmentData
        );

        const second = await assessmentMock.createAssessment(
            courseId,
            {
                ...assessmentData,
                title: "Second Assessment"
            }
        );

        await assessmentMock.deleteAssessment(first.id);

        const assessments = await assessmentMock.getCourseAssessments(
            courseId
        );

        expect(assessments).toHaveLength(2);

        expect(assessments).toEqual(
            expect.arrayContaining([
                expect.objectContaining({ id: 1 }),
                second
            ])
        );
    });

    test("preserves a published assessment after a rejected deletion", async () => {
        const before = await assessmentMock.getAssessment(1);

        await expect(
            assessmentMock.deleteAssessment(1)
        ).rejects.toThrow(
            "Only draft assessments can be modified."
        );

        const after = await assessmentMock.getAssessment(1);

        expect(after).toEqual(before);
    });

    test("preserves a draft assessment after an unauthorized deletion attempt", async () => {
        const created = await assessmentMock.createAssessment(
            courseId,
            assessmentData
        );

        const trainerSession = {
            user: {
                id: trainerId,
                roles: ["TRAINER"]
            }
        };

        loadSession.mockReturnValue({
            user: {
                id: 1,
                roles: ["LEARNER"]
            }
        });

        await expect(
            assessmentMock.deleteAssessment(created.id)
        ).rejects.toThrow("Trainer access required.");

        loadSession.mockReturnValue(trainerSession);

        const details = await assessmentMock.getAssessment(
            created.id
        );

        expect(details.assessment).toEqual(created);
    });

    test("returns a defensive copy when creating an assessment", async () => {
        const created = await assessmentMock.createAssessment(
            courseId,
            assessmentData
        );

        const assessmentId = created.id;

        created.title = "Unauthorized Change";
        created.status = "PUBLISHED";

        const details = await assessmentMock.getAssessment(
            assessmentId
        );

        expect(details.assessment.title).toBe(
            assessmentData.title
        );

        expect(details.assessment.status).toBe("DRAFT");
    });

    test("returns defensive copies in course assessment listings", async () => {
        const assessments =
            await assessmentMock.getCourseAssessments(courseId);

        assessments[0].title = "Unauthorized Change";
        assessments[0].status = "DRAFT";

        const details = await assessmentMock.getAssessment(1);

        expect(details.assessment.title).toBe(
            "Java Fundamentals Quiz"
        );

        expect(details.assessment.status).toBe("PUBLISHED");
    });

    test("returns a defensive copy of assessment details", async () => {
        const details = await assessmentMock.getAssessment(1);

        details.assessment.title = "Unauthorized Change";
        details.assessment.status = "DRAFT";

        const retrieved = await assessmentMock.getAssessment(1);

        expect(retrieved.assessment.title).toBe(
            "Java Fundamentals Quiz"
        );

        expect(retrieved.assessment.status).toBe("PUBLISHED");
    });

    test("returns defensive copies of nested question objects", async () => {
        const details = await assessmentMock.getAssessment(1);

        const originalText = details.questions[0].questionText;
        const originalPoints = details.questions[0].points;

        details.questions[0].questionText = "Changed Question";
        details.questions[0].points = 999;

        const retrieved = await assessmentMock.getAssessment(1);

        expect(retrieved.questions[0].questionText).toBe(
            originalText
        );

        expect(retrieved.questions[0].points).toBe(
            originalPoints
        );
    });

    test("returns defensive copies of nested answer options", async () => {
        const details = await assessmentMock.getAssessment(1);

        const option = details.questions[0].options[0];

        const originalText = option.optionText;
        const originalCorrect = option.correct;

        option.optionText = "Changed Option";
        option.correct = !originalCorrect;

        const retrieved = await assessmentMock.getAssessment(1);

        expect(
            retrieved.questions[0].options[0].optionText
        ).toBe(originalText);

        expect(
            retrieved.questions[0].options[0].correct
        ).toBe(originalCorrect);
    });

    test("protects stored question and option arrays", async () => {
        const details = await assessmentMock.getAssessment(1);

        details.questions[0].options.length = 0;
        details.questions.length = 0;

        const retrieved = await assessmentMock.getAssessment(1);

        expect(retrieved.questions).toHaveLength(5);

        expect(
            retrieved.questions[0].options
        ).toHaveLength(4);
    });

    test("does not mutate the original assessment creation request", async () => {
        const request = {
            ...assessmentData,
            title: "   Practice Assessment   "
        };

        const original = { ...request };

        await assessmentMock.createAssessment(
            courseId,
            request
        );

        expect(request).toEqual(original);
    });

    test("does not mutate the original assessment update request", async () => {
        const created = await assessmentMock.createAssessment(
            courseId,
            assessmentData
        );

        const request = {
            ...assessmentData,
            title: "   Updated Assessment   "
        };

        const original = { ...request };

        await assessmentMock.updateAssessment(
            created.id,
            request
        );

        expect(request).toEqual(original);
    });

});
