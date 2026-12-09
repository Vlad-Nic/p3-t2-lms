
import { assessmentApi } from "../services/assessmentApi.js";
import { apiClient } from "../../../services/apiClient.js";

jest.mock("../../../services/apiClient.js", () => ({
    apiClient: {
        get: jest.fn(),
        post: jest.fn(),
        put: jest.fn(),
        delete: jest.fn()
    }
}));

beforeEach(() => {
    jest.resetAllMocks();
});

const assessment = {
    id: 1,
    courseId: 101,
    title: "Java Fundamentals Quiz",
    description: "Test your Java knowledge.",
    passingPercentage: 70,
    status: "DRAFT"
};

describe("assessmentApi - trainer operations", () => {

    test("creates an assessment for the specified course", async () => {
        const request = {
            title: "Java Fundamentals Quiz",
            description: "Test your Java knowledge.",
            passingPercentage: 70
        };

        apiClient.post.mockResolvedValue(assessment);

        const result = await assessmentApi.createAssessment(
            101,
            request
        );

        expect(apiClient.post).toHaveBeenCalledTimes(1);

        expect(apiClient.post).toHaveBeenCalledWith(
            "/courses/101/assessments",
            request
        );

        expect(result).toEqual(assessment);
    });

    test("retrieves assessments belonging to a course", async () => {
        apiClient.get.mockResolvedValue([assessment]);

        const result =
            await assessmentApi.getCourseAssessments(101);

        expect(apiClient.get).toHaveBeenCalledWith(
            "/courses/101/assessments"
        );

        expect(result).toEqual([assessment]);
    });

    test("returns an empty list when a course has no assessments", async () => {
        apiClient.get.mockResolvedValue([]);

        const result =
            await assessmentApi.getCourseAssessments(101);

        expect(result).toEqual([]);
    });

    test("retrieves assessment details by ID", async () => {
        const detail = {
            assessment,
            questions: []
        };

        apiClient.get.mockResolvedValue(detail);

        const result = await assessmentApi.getAssessment(1);

        expect(apiClient.get).toHaveBeenCalledWith(
            "/assessments/1"
        );

        expect(result).toEqual(detail);
    });

    test("normalizes persisted trainer questions and preserves IDs, points, order and answer keys", async () => {
        const first = { id: 14, assessmentId: 1, questionText: "First question?", points: 10, displayOrder: 2 };
        const second = { id: 19, assessmentId: 1, questionText: "Second question?", points: 20, displayOrder: 5 };
        const options = [
            { id: 31, questionId: 14, optionText: "A", correct: true, displayOrder: 1 },
            { id: 32, questionId: 14, optionText: "B", correct: false, displayOrder: 2 }
        ];
        const wireDetail = { assessment, questions: [
            { question: first, options },
            { question: second, options: [] }
        ] };
        apiClient.get.mockResolvedValue(wireDetail);

        const result = await assessmentApi.getAssessment(1);

        expect(result).toEqual({ assessment, questions: [
            { ...first, options }, { ...second, options: [] }
        ] });
        expect(result.questions.reduce((sum, q) => sum + q.points, 0)).toBe(30);
        expect(Math.max(0, ...result.questions.map(q => q.displayOrder)) + 1).toBe(6);
        expect(wireDetail.questions[0]).toEqual({ question: first, options });
    });

    test("updates an existing assessment", async () => {
        const request = {
            title: "Updated Java Quiz",
            description: "Updated description.",
            passingPercentage: 80
        };

        const updated = {
            ...assessment,
            ...request
        };

        apiClient.put.mockResolvedValue(updated);

        const result = await assessmentApi.updateAssessment(
            1,
            request
        );

        expect(apiClient.put).toHaveBeenCalledWith(
            "/assessments/1",
            request
        );

        expect(result).toEqual(updated);
    });

    test("deletes an assessment by ID", async () => {
        apiClient.delete.mockResolvedValue(null);

        const result = await assessmentApi.deleteAssessment(1);

        expect(apiClient.delete).toHaveBeenCalledWith(
            "/assessments/1"
        );

        expect(result).toBeNull();
    });

    test("publishes an assessment", async () => {
        const published = {
            ...assessment,
            status: "PUBLISHED"
        };

        apiClient.post.mockResolvedValue(published);

        const result = await assessmentApi.publishAssessment(1);

        expect(apiClient.post).toHaveBeenCalledWith(
            "/assessments/1/publish"
        );

        expect(result).toEqual(published);
    });

    test("closes an assessment", async () => {
        const closed = {
            ...assessment,
            status: "CLOSED"
        };

        apiClient.post.mockResolvedValue(closed);

        const result = await assessmentApi.closeAssessment(1);

        expect(apiClient.post).toHaveBeenCalledWith(
            "/assessments/1/close"
        );

        expect(result).toEqual(closed);
    });
});

describe("assessmentApi - learner operations", () => {

    test("retrieves published assessments for a course", async () => {
        const published = {
            ...assessment,
            status: "PUBLISHED"
        };

        apiClient.get.mockResolvedValue([published]);

        const result =
            await assessmentApi.getPublishedAssessments(101);

        expect(apiClient.get).toHaveBeenCalledWith(
            "/courses/101/learner-assessments"
        );

        expect(result).toEqual([published]);
    });

    test("retrieves learner-facing assessment details", async () => {
        const detail = {
            assessment: {
                ...assessment,
                status: "PUBLISHED"
            },
            questions: [
                {
                    id: 1,
                    questionText: "Which keyword creates an object?",
                    points: 10,
                    options: [
                        { id: 1, optionText: "new" },
                        { id: 2, optionText: "class" }
                    ]
                }
            ]
        };

        apiClient.get.mockResolvedValue(detail);

        const result =
            await assessmentApi.getLearnerAssessment(1);

        expect(apiClient.get).toHaveBeenCalledWith(
            "/learner-assessments/1"
        );

        expect(result).toEqual(detail);
    });

    test("submits selected answers for grading", async () => {
        const answers = [
            {
                questionId: 1,
                selectedOptionId: 1
            },
            {
                questionId: 2,
                selectedOptionId: 4
            }
        ];

        const submissionResult = {
            attempt: {
                id: 10,
                assessmentId: 1,
                score: 20,
                maxScore: 20,
                percentage: 100,
                passed: true
            },
            answers: [
                {
                    questionId: 1,
                    selectedOptionId: 1,
                    awardedPoints: 10
                },
                {
                    questionId: 2,
                    selectedOptionId: 4,
                    awardedPoints: 10
                }
            ]
        };

        apiClient.post.mockResolvedValue(submissionResult);

        const result = await assessmentApi.submitAssessment(
            1,
            answers
        );

        expect(apiClient.post).toHaveBeenCalledTimes(1);

        expect(apiClient.post).toHaveBeenCalledWith(
            "/assessments/1/attempts",
            { answers }
        );

        expect(result).toEqual(submissionResult);
    });
});

describe("assessmentApi - attempt operations", () => {

    const attempt = {
        id: 10,
        assessmentId: 1,
        enrollmentId: 5,
        learnerId: 20,
        score: 40,
        maxScore: 50,
        percentage: 80,
        passed: true,
        submittedAt: "2026-12-04T12:00:00Z"
    };

    test("retrieves attempts for a specific assessment", async () => {
        apiClient.get.mockResolvedValue([attempt]);

        const result =
            await assessmentApi.getAssessmentAttempts(1);

        expect(apiClient.get).toHaveBeenCalledWith(
            "/assessments/1/attempts"
        );

        expect(result).toEqual([attempt]);
    });

    test("retrieves all attempts for the current learner", async () => {
        apiClient.get.mockResolvedValue([attempt]);

        const result = await assessmentApi.getMyAttempts();

        expect(apiClient.get).toHaveBeenCalledWith(
            "/attempts"
        );

        expect(result).toEqual([attempt]);
    });

    test("returns an empty list when the learner has no attempts", async () => {
        apiClient.get.mockResolvedValue([]);

        const result = await assessmentApi.getMyAttempts();

        expect(result).toEqual([]);
    });

    test("retrieves individual attempt details", async () => {
        const detail = {
            attempt,
            answers: [
                {
                    id: 1,
                    questionId: 1,
                    selectedOptionId: 2,
                    awardedPoints: 10
                }
            ]
        };

        apiClient.get.mockResolvedValue(detail);

        const result = await assessmentApi.getAttemptDetails(10);

        expect(apiClient.get).toHaveBeenCalledWith(
            "/attempts/10"
        );

        expect(result).toEqual(detail);
    });
});

describe("assessmentApi - error propagation", () => {

    test.each([
        ["createAssessment", "post", [101, {}]],
        ["getCourseAssessments", "get", [101]],
        ["getAssessment", "get", [1]],
        ["updateAssessment", "put", [1, {}]],
        ["deleteAssessment", "delete", [1]],
        ["publishAssessment", "post", [1]],
        ["closeAssessment", "post", [1]],
        ["getPublishedAssessments", "get", [101]],
        ["getLearnerAssessment", "get", [1]],
        ["submitAssessment", "post", [1, []]],
        ["getAssessmentAttempts", "get", [1]],
        ["getMyAttempts", "get", []],
        ["getAttemptDetails", "get", [10]]
    ])("%s propagates API errors", async (method, httpMethod, args) => {
        const error = new Error("Request failed");

        apiClient[httpMethod].mockRejectedValue(error);

        await expect(
            assessmentApi[method](...args)
        ).rejects.toBe(error);

        expect(apiClient[httpMethod]).toHaveBeenCalledTimes(1);
    });
});


describe("assessmentApi - question operations", () => {

    const request = {
        questionText: "Which keyword is used for inheritance in Java?",
        points: 10,
        displayOrder: 1
    };

    const question = {
        id: 5,
        assessmentId: 1,
        ...request
    };

    test("adds a question to an assessment", async () => {
        apiClient.post.mockResolvedValue(question);

        const result = await assessmentApi.addQuestion(
            1,
            request
        );

        expect(apiClient.post).toHaveBeenCalledTimes(1);

        expect(apiClient.post).toHaveBeenCalledWith(
            "/assessments/1/questions",
            request
        );

        expect(result).toEqual(question);
    });

    test("retrieves questions belonging to an assessment", async () => {
        apiClient.get.mockResolvedValue([question]);

        const result = await assessmentApi.getQuestions(1);

        expect(apiClient.get).toHaveBeenCalledTimes(1);

        expect(apiClient.get).toHaveBeenCalledWith(
            "/assessments/1/questions"
        );

        expect(result).toEqual([question]);
    });

    test("returns an empty list when an assessment has no questions", async () => {
        apiClient.get.mockResolvedValue([]);

        const result = await assessmentApi.getQuestions(1);

        expect(result).toEqual([]);
    });

    test("updates an existing question", async () => {
        const updatedRequest = {
            questionText: "Which Java keyword extends a class?",
            points: 20,
            displayOrder: 2
        };

        const updatedQuestion = {
            ...question,
            ...updatedRequest
        };

        apiClient.put.mockResolvedValue(updatedQuestion);

        const result = await assessmentApi.updateQuestion(
            5,
            updatedRequest
        );

        expect(apiClient.put).toHaveBeenCalledTimes(1);

        expect(apiClient.put).toHaveBeenCalledWith(
            "/questions/5",
            updatedRequest
        );

        expect(result).toEqual(updatedQuestion);
    });

    test("deletes an existing question", async () => {
        apiClient.delete.mockResolvedValue(null);

        const result = await assessmentApi.deleteQuestion(5);

        expect(apiClient.delete).toHaveBeenCalledTimes(1);

        expect(apiClient.delete).toHaveBeenCalledWith(
            "/questions/5"
        );

        expect(result).toBeNull();
    });

    test.each([
        ["addQuestion", "post", [1, request]],
        ["getQuestions", "get", [1]],
        ["updateQuestion", "put", [5, request]],
        ["deleteQuestion", "delete", [5]]
    ])("%s propagates API errors", async (method, httpMethod, args) => {
        const error = new Error("Question operation failed");

        apiClient[httpMethod].mockRejectedValue(error);

        await expect(
            assessmentApi[method](...args)
        ).rejects.toBe(error);

        expect(apiClient[httpMethod]).toHaveBeenCalledTimes(1);
    });
});

describe("assessmentApi - option operations", () => {

    const request = {
        optionText: "extends",
        correct: true,
        displayOrder: 1
    };

    const option = {
        id: 11,
        questionId: 5,
        ...request
    };

    test("adds an option to a question", async () => {
        apiClient.post.mockResolvedValue(option);

        const result = await assessmentApi.addOption(
            5,
            request
        );

        expect(apiClient.post).toHaveBeenCalledTimes(1);

        expect(apiClient.post).toHaveBeenCalledWith(
            "/questions/5/options",
            request
        );

        expect(result).toEqual(option);
    });

    test("adds an incorrect answer option", async () => {
        const incorrectRequest = {
            optionText: "implements",
            correct: false,
            displayOrder: 2
        };

        const incorrectOption = {
            id: 12,
            questionId: 5,
            ...incorrectRequest
        };

        apiClient.post.mockResolvedValue(incorrectOption);

        const result = await assessmentApi.addOption(
            5,
            incorrectRequest
        );

        expect(apiClient.post).toHaveBeenCalledWith(
            "/questions/5/options",
            incorrectRequest
        );

        expect(result).toEqual(incorrectOption);
    });

    test("retrieves options belonging to a question", async () => {
        apiClient.get.mockResolvedValue([option]);

        const result = await assessmentApi.getOptions(5);

        expect(apiClient.get).toHaveBeenCalledTimes(1);

        expect(apiClient.get).toHaveBeenCalledWith(
            "/questions/5/options"
        );

        expect(result).toEqual([option]);
    });

    test("returns an empty list when a question has no options", async () => {
        apiClient.get.mockResolvedValue([]);

        const result = await assessmentApi.getOptions(5);

        expect(result).toEqual([]);
    });

    test("updates an existing option", async () => {
        const updatedRequest = {
            optionText: "Updated answer",
            correct: false,
            displayOrder: 2
        };

        const updatedOption = {
            ...option,
            ...updatedRequest
        };

        apiClient.put.mockResolvedValue(updatedOption);

        const result = await assessmentApi.updateOption(
            11,
            updatedRequest
        );

        expect(apiClient.put).toHaveBeenCalledTimes(1);

        expect(apiClient.put).toHaveBeenCalledWith(
            "/options/11",
            updatedRequest
        );

        expect(result).toEqual(updatedOption);
    });

    test("deletes an existing option", async () => {
        apiClient.delete.mockResolvedValue(null);

        const result = await assessmentApi.deleteOption(11);

        expect(apiClient.delete).toHaveBeenCalledTimes(1);

        expect(apiClient.delete).toHaveBeenCalledWith(
            "/options/11"
        );

        expect(result).toBeNull();
    });

    test.each([
        ["addOption", "post", [5, request]],
        ["getOptions", "get", [5]],
        ["updateOption", "put", [11, request]],
        ["deleteOption", "delete", [11]]
    ])("%s propagates API errors", async (method, httpMethod, args) => {
        const error = new Error("Option operation failed");

        apiClient[httpMethod].mockRejectedValue(error);

        await expect(
            assessmentApi[method](...args)
        ).rejects.toBe(error);

        expect(apiClient[httpMethod]).toHaveBeenCalledTimes(1);
    });
});

describe("assessmentApi - trainer result operations", () => {

    const attempt = {
        id: 10,
        assessmentId: 1,
        enrollmentId: 5,
        learnerId: 20,
        score: 40,
        maxScore: 50,
        percentage: 80,
        passed: true,
        submittedAt: "2026-12-04T12:00:00"
    };

    test("retrieves all results for an assessment", async () => {
        const results = [
            attempt,
            {
                ...attempt,
                id: 11,
                enrollmentId: 6,
                learnerId: 21,
                score: 30,
                percentage: 60,
                passed: false
            }
        ];

        apiClient.get.mockResolvedValue(results);

        const result =
            await assessmentApi.getAssessmentResults(1);

        expect(apiClient.get).toHaveBeenCalledTimes(1);

        expect(apiClient.get).toHaveBeenCalledWith(
            "/assessments/1/results"
        );

        expect(result).toEqual(results);
    });

    test("returns an empty list when an assessment has no results", async () => {
        apiClient.get.mockResolvedValue([]);

        const result =
            await assessmentApi.getAssessmentResults(1);

        expect(result).toEqual([]);
    });

    test("retrieves assessment results for a specific learner", async () => {
        apiClient.get.mockResolvedValue([attempt]);

        const result =
            await assessmentApi.getLearnerAssessmentResults(
                1,
                20
            );

        expect(apiClient.get).toHaveBeenCalledTimes(1);

        expect(apiClient.get).toHaveBeenCalledWith(
            "/assessments/1/results/learners/20"
        );

        expect(result).toEqual([attempt]);
    });

    test("returns an empty list when a learner has no results", async () => {
        apiClient.get.mockResolvedValue([]);

        const result =
            await assessmentApi.getLearnerAssessmentResults(
                1,
                20
            );

        expect(result).toEqual([]);
    });

    test("retrieves detailed results for a submitted attempt", async () => {
        const detail = {
            attempt,
            answers: [
                {
                    id: 1,
                    questionId: 1,
                    selectedOptionId: 2,
                    awardedPoints: 10
                },
                {
                    id: 2,
                    questionId: 2,
                    selectedOptionId: 5,
                    awardedPoints: 0
                }
            ]
        };

        apiClient.get.mockResolvedValue(detail);

        const result =
            await assessmentApi.getResultDetails(10);

        expect(apiClient.get).toHaveBeenCalledTimes(1);

        expect(apiClient.get).toHaveBeenCalledWith(
            "/results/10"
        );

        expect(result).toEqual(detail);
    });

    test.each([
        ["getAssessmentResults", [1]],
        ["getLearnerAssessmentResults", [1, 20]],
        ["getResultDetails", [10]]
    ])("%s propagates API errors", async (method, args) => {
        const error = new Error("Unable to retrieve results");

        apiClient.get.mockRejectedValue(error);

        await expect(
            assessmentApi[method](...args)
        ).rejects.toBe(error);

        expect(apiClient.get).toHaveBeenCalledTimes(1);
    });
});

