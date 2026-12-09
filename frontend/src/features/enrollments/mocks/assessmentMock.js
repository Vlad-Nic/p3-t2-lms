import { loadSession } from "../../identity/services/session.js";
import { enrollmentMock } from "./enrollmentMock.js";

const assessments = [
    {
        id: 1,
        courseId: 101,
        title: "Java Fundamentals Quiz",
        description: "Test your understanding of core Java concepts.",
        status: "PUBLISHED",
        passingPercentage: 70
    }
];

const questions = [
    {
        id: 1,
        questionText: "Which keyword is used to inherit a class in Java?",
        points: 10,
        displayOrder: 1,
        options: [
            { id: 1, optionText: "implements", displayOrder: 1 },
            { id: 2, optionText: "extends", displayOrder: 2 },
            { id: 3, optionText: "inherits", displayOrder: 3 },
            { id: 4, optionText: "super", displayOrder: 4 }
        ]
    },
    {
        id: 2,
        questionText: "Which data type stores true or false values?",
        points: 10,
        displayOrder: 2,
        options: [
            { id: 5, optionText: "int", displayOrder: 1 },
            { id: 6, optionText: "String", displayOrder: 2 },
            { id: 7, optionText: "boolean", displayOrder: 3 },
            { id: 8, optionText: "double", displayOrder: 4 }
        ]
    },
    {
        id: 3,
        questionText: "Which collection prevents duplicate elements?",
        points: 10,
        displayOrder: 3,
        options: [
            { id: 9, optionText: "ArrayList", displayOrder: 1 },
            { id: 10, optionText: "LinkedList", displayOrder: 2 },
            { id: 11, optionText: "HashSet", displayOrder: 3 },
            { id: 12, optionText: "Array", displayOrder: 4 }
        ]
    },
    {
        id: 4,
        questionText: "Which principle hides internal implementation details?",
        points: 10,
        displayOrder: 4,
        options: [
            { id: 13, optionText: "Encapsulation", displayOrder: 1 },
            { id: 14, optionText: "Compilation", displayOrder: 2 },
            { id: 15, optionText: "Iteration", displayOrder: 3 },
            { id: 16, optionText: "Instantiation", displayOrder: 4 }
        ]
    },
    {
        id: 5,
        questionText: "Which block executes after try and catch, even when an exception occurs?",
        points: 10,
        displayOrder: 5,
        options: [
            { id: 17, optionText: "throw", displayOrder: 1 },
            { id: 18, optionText: "throws", displayOrder: 2 },
            { id: 19, optionText: "final", displayOrder: 3 },
            { id: 20, optionText: "finally", displayOrder: 4 }
        ]
    }
];

const correctAnswers = {
    1: 2,
    2: 7,
    3: 11,
    4: 13,
    5: 20
};

for (const question of questions) {
    for (const option of question.options) {
        option.correct =
            correctAnswers[question.id] === option.id;
    }
}

const questionBank = new Map([
    [1, questions]
]);

const deletedAssessmentIds = new Set();
const deletedQuestionIds = new Set();
const deletedOptionIds = new Set();

const MAX_ASSESSMENT_POINTS = 2147483647;

let nextAssessmentId = 2;
let nextQuestionId = 6;
let nextOptionId = 21;

let attempts = [];
let nextAttemptId = 1;
let nextAnswerId = 1;

function currentLearnerId() {
    const id = loadSession()?.user?.id;

    if (id == null) {
        throw new Error("Authentication required.");
    }

    return id;
}

function requireLearner() {
    const learnerId = currentLearnerId();

    const roles = loadSession()?.user?.roles ?? [];

    if (!roles.includes("LEARNER")) {
        throw new Error(
            "An active learner account is required."
        );
    }

    return learnerId;
}

async function requireEnrollment(courseId) {
    const learnerId = requireLearner();

    const enrollments =
        await enrollmentMock.getEnrollments();

    const enrollment = enrollments.find(
        item =>
            item.courseId === courseId &&
            item.learnerId === learnerId &&
            item.status === "ACTIVE"
    );

    if (!enrollment) {
        throw new Error(
            "You must enroll in this course first."
        );
    }

    return enrollment;
}

async function requireLearnerAssessmentAccess(assessmentId) {
    requireLearner();

    const assessment = requireAssessment(assessmentId);

    if (assessment.status !== "PUBLISHED") {
        throw new Error("Assessment not found.");
    }

    const enrollment = await requireEnrollment(
        assessment.courseId
    );

    return { assessment, enrollment };
}

async function requireLearnerAssessment(assessmentId) {
    const { assessment } =
        await requireLearnerAssessmentAccess(assessmentId);

    return assessment;
}

function requireTrainer() {
    const roles = loadSession()?.user?.roles ?? [];

    if (!roles.includes("TRAINER")) {
        throw new Error("Trainer access required.");
    }
}

function requireResultViewer() {
    currentLearnerId();

    const roles = loadSession()?.user?.roles ?? [];

    if (
        !roles.includes("TRAINER") &&
        !roles.includes("ADMIN")
    ) {
        throw new Error(
            "Trainer or administrator access required."
        );
    }
}

function validateCourseId(courseId) {
    if (!Number.isInteger(courseId) || courseId <= 0) {
        throw new Error("A valid course ID is required.");
    }
}

function validateAssessmentData(data) {
    if (
        typeof data?.title !== "string" ||
        data.title.trim().length === 0
    ) {
        throw new Error("Assessment title is required.");
    }

    const title = data.title.trim();

    if (title.length > 255) {
        throw new Error(
            "Assessment title must not exceed 255 characters."
        );
    }

    const passingPercentage = data.passingPercentage;

    if (
        !Number.isFinite(passingPercentage) ||
        passingPercentage < 0 ||
        passingPercentage > 100
    ) {
        throw new Error(
            "Passing percentage must be a number between 0 and 100."
        );
    }

    if (!Number.isInteger(passingPercentage)) {
        throw new Error("Passing percentage must be a whole number.");
    }

    return {
        title,
        description: data.description,
        passingPercentage
    };
}

function validateQuestionData(data) {
    if (
        typeof data?.questionText !== "string" ||
        data.questionText.trim().length === 0
    ) {
        throw new Error("Question text is required.");
    }

    const questionText = data.questionText.trim();

    const points = data.points;

    if (points === null || points === undefined) {
        throw new Error("Question points are required.");
    }

    if (!Number.isInteger(points) || points <= 0) {
        throw new Error(
            "Question points must be greater than zero."
        );
    }

    const displayOrder = data.displayOrder;

    if (
        displayOrder === null ||
        displayOrder === undefined
    ) {
        throw new Error("Display order is required.");
    }

    if (
        !Number.isInteger(displayOrder) ||
        displayOrder <= 0
    ) {
        throw new Error(
            "Display order must be greater than zero."
        );
    }

    return {
        questionText,
        points,
        displayOrder
    };
}

function validateOptionData(data) {
    if (
        typeof data?.optionText !== "string" ||
        data.optionText.trim().length === 0
    ) {
        throw new Error("Option text is required.");
    }

    const optionText = data.optionText.trim();

    const correct = data.correct;

    if (correct === null || correct === undefined) {
        throw new Error(
            "Correct-answer flag is required."
        );
    }

    if (typeof correct !== "boolean") {
        throw new Error(
            "Correct-answer flag must be a boolean."
        );
    }

    const displayOrder = data.displayOrder;

    if (
        displayOrder === null ||
        displayOrder === undefined
    ) {
        throw new Error("Display order is required.");
    }

    if (
        !Number.isInteger(displayOrder) ||
        displayOrder <= 0
    ) {
        throw new Error(
            "Display order must be greater than zero."
        );
    }

    return {
        optionText,
        correct,
        displayOrder
    };
}

function toOptionResponse(questionId, option) {
    return {
        id: option.id,
        questionId,
        optionText: option.optionText,
        correct: option.correct,
        displayOrder: option.displayOrder
    };
}

function toQuestionResponse(assessmentId, question) {
    return {
        id: question.id,
        assessmentId,
        questionText: question.questionText,
        points: question.points,
        displayOrder: question.displayOrder
    };
}

function requireAssessment(assessmentId) {
    const assessment = assessments.find(
        item => item.id === assessmentId
    );

    if (
        !assessment ||
        deletedAssessmentIds.has(assessmentId)
    ) {
        throw new Error("Assessment not found.");
    }

    return assessment;
}

function requireDraftAssessment(assessmentId) {
    const assessment = requireAssessment(assessmentId);

    if (assessment.status !== "DRAFT") {
        throw new Error(
            "Only draft assessments can be modified."
        );
    }

    return assessment;
}

function requireQuestion(questionId) {
    if (deletedQuestionIds.has(questionId)) {
        throw new Error("Question not found.");
    }

    for (const [assessmentId, questions] of questionBank) {
        const question = questions.find(
            item => item.id === questionId
        );

        if (question) {
            requireAssessment(assessmentId);

            return {
                assessmentId,
                question
            };
        }
    }

    throw new Error("Question not found.");
}

function requireOption(optionId) {
    if (deletedOptionIds.has(optionId)) {
        throw new Error("Option not found.");
    }

    for (const questions of questionBank.values()) {
        for (const question of questions) {
            const option = question.options.find(
                item => item.id === optionId
            );

            if (option) {
                const { assessmentId } =
                    requireQuestion(question.id);

                return {
                    assessmentId,
                    question,
                    option
                };
            }
        }
    }

    throw new Error("Option not found.");
}

function getActiveQuestions(assessmentId) {
    return (questionBank.get(assessmentId) ?? [])
        .filter(question =>
            !deletedQuestionIds.has(question.id)
        );
}

function getActiveOptions(question) {
    return question.options.filter(
        option => !deletedOptionIds.has(option.id)
    );
}

function compareByDisplayOrderAndId(first, second) {
    return (
        first.displayOrder - second.displayOrder ||
        first.id - second.id
    );
}

function toTrainerQuestionDetail(question) {
    return {
        ...question,
        options: getActiveOptions(question)
            .map(option => ({ ...option }))
    };
}

function toLearnerQuestionDetail(question) {
    return {
        ...question,
        options: getActiveOptions(question)
            .map(option => ({
                id: option.id,
                optionText: option.optionText,
                displayOrder: option.displayOrder
            }))
    };
}

function validateAssessmentForPublication(assessmentId) {
    const questions = getActiveQuestions(assessmentId);

    if (questions.length === 0) {
        throw new Error(
            "Add at least one question before publishing."
        );
    }

    const optionGroups = questions.map(getActiveOptions);

    if (
        optionGroups.some(options =>
            options.length < 2 ||
            !options.some(option => option.correct)
        )
    ) {
        throw new Error(
            "Every question needs at least two options and a correct answer."
        );
    }

    if (
        optionGroups.some(options =>
            options.filter(option => option.correct)
                .length !== 1
        )
    ) {
        throw new Error(
            "Every question must have exactly one correct answer."
        );
    }

    const totalPoints = questions.reduce(
        (total, question) => total + question.points,
        0
    );

    if (totalPoints > MAX_ASSESSMENT_POINTS) {
        throw new Error(
            "Assessment total points exceed the supported maximum."
        );
    }
}

function validateSubmissionAnswers(answers, questions) {
    if (!Array.isArray(answers) || answers.length === 0) {
        throw new Error("At least one answer is required.");
    }

    for (const answer of answers) {
        if (answer == null) {
            throw new Error("Answer cannot be null.");
        }

        if (
            !Number.isInteger(answer.questionId) ||
            answer.questionId <= 0
        ) {
            throw new Error(
                "A valid question ID is required."
            );
        }

        if (
            !Number.isInteger(answer.selectedOptionId) ||
            answer.selectedOptionId <= 0
        ) {
            throw new Error(
                "A valid selected option ID is required."
            );
        }
    }

    const uniqueQuestionIds = new Set(
        answers.map(answer => answer.questionId)
    );

    if (
        answers.length !== questions.length ||
        uniqueQuestionIds.size !== questions.length
    ) {
        throw new Error(
            "Answer every question before submitting."
        );
    }
}

function gradeSubmissionAnswers(answers, questions) {
    const answersByQuestionId = new Map(
        answers.map(answer => [
            answer.questionId,
            answer
        ])
    );

    return [...questions]
        .sort(compareByDisplayOrderAndId)
        .map(question => {
            const answer = answersByQuestionId.get(
                question.id
            );

            const selectedOption = answer
                ? getActiveOptions(question).find(
                    option =>
                        option.id === answer.selectedOptionId
                )
                : undefined;

            if (!selectedOption) {
                throw new Error("Invalid answer selection.");
            }

            return {
                questionId: question.id,
                selectedOptionId: selectedOption.id,
                awardedPoints:
                    selectedOption.correct === true
                        ? question.points
                        : 0
            };
        });
}

function copyAttemptResult(result) {
    return {
        attempt: { ...result.attempt },
        answers: result.answers.map(
            answer => ({ ...answer })
        )
    };
}

function getAttemptSummaries(predicate) {
    return attempts
        .filter(result => predicate(result.attempt))
        .map(result => ({ ...result.attempt }))
        .reverse();
}

function getLearnerAttemptSummaries(
    learnerId,
    assessmentId
) {
    return getAttemptSummaries(
        attempt =>
            attempt.learnerId === learnerId &&
            (
                assessmentId === undefined ||
                attempt.assessmentId === assessmentId
            )
    );
}

export const assessmentMock = {

    async getPublishedAssessments(courseId) {
        await requireEnrollment(courseId);

        return assessments
            .filter(
                assessment =>
                    assessment.courseId === courseId &&
                    assessment.status === "PUBLISHED" &&
                    !deletedAssessmentIds.has(assessment.id)
            )
            .map(assessment => ({ ...assessment }));
    },

    async getLearnerAssessment(assessmentId) {
        const assessment =
            await requireLearnerAssessment(assessmentId);

        return {
            assessment: { ...assessment },
            questions: getActiveQuestions(assessmentId)
                .map(toLearnerQuestionDetail)
        };
    },

    async submitAssessment(assessmentId, answers) {
        const { assessment, enrollment } =
            await requireLearnerAssessmentAccess(assessmentId);

        const questions = getActiveQuestions(assessmentId);

        validateSubmissionAnswers(answers, questions);

        const gradedAnswers = gradeSubmissionAnswers(
            answers,
            questions
        );

        const maxScore = questions.reduce(
            (total, question) => total + question.points,
            0
        );

        const score = gradedAnswers.reduce(
            (total, answer) => total + answer.awardedPoints,
            0
        );

        const percentage = score / maxScore * 100;
        const user = loadSession()?.user;
        const learnerName = [user?.firstName, user?.lastName].filter(Boolean).join(" ").trim();

        const result = {
            attempt: {
                id: nextAttemptId++,
                assessmentId,
                enrollmentId: enrollment.id,
                learnerId: enrollment.learnerId,
                ...(learnerName ? { learnerName } : {}),
                score,
                maxScore,
                percentage,
                passed:
                    percentage >= assessment.passingPercentage,
                submittedAt: new Date().toISOString()
            },
            answers: gradedAnswers.map(answer => ({
                id: nextAnswerId++,
                ...answer
            }))
        };

        attempts.push(result);

        return copyAttemptResult(result);
    },

    async getAssessmentAttempts(assessmentId) {
        const learnerId = requireLearner();

        return getLearnerAttemptSummaries(
            learnerId,
            assessmentId
        );
    },

    async getMyAttempts() {
        const learnerId = requireLearner();

        return getLearnerAttemptSummaries(learnerId);
    },

    async getAttemptDetails(attemptId) {
        const learnerId = requireLearner();

        const result = attempts.find(
            item =>
                item.attempt.id === attemptId &&
                item.attempt.learnerId === learnerId
        );

        if (!result) {
            throw new Error("Attempt not found.");
        }

        return copyAttemptResult(result);
    },

    async getAssessmentResults(assessmentId) {
        requireResultViewer();

        requireAssessment(assessmentId);

        return getAttemptSummaries(
            attempt =>
                attempt.assessmentId === assessmentId
        );
    },

    async getLearnerAssessmentResults(
        assessmentId,
        learnerId
    ) {
        requireResultViewer();

        requireAssessment(assessmentId);

        return getAttemptSummaries(
            attempt =>
                attempt.assessmentId === assessmentId &&
                attempt.learnerId === learnerId
        );
    },

    async getResultDetails(attemptId) {
        requireResultViewer();

        const result = attempts.find(
            item => item.attempt.id === attemptId
        );

        if (!result) {
            throw new Error("Attempt not found.");
        }

        requireAssessment(result.attempt.assessmentId);

        return copyAttemptResult(result);
    },

    async getCourseAssessments(courseId) {
        requireTrainer();

        return assessments
            .filter(
                assessment =>
                    assessment.courseId === courseId &&
                    !deletedAssessmentIds.has(assessment.id)
            )
            .map(assessment => ({ ...assessment }));
    },

    async createAssessment(courseId, data) {
        requireTrainer();
        validateCourseId(courseId);

        const validatedData = validateAssessmentData(data);

        const assessment = {
            id: nextAssessmentId++,
            courseId,
            title: validatedData.title,
            description: validatedData.description,
            passingPercentage: validatedData.passingPercentage,
            status: "DRAFT"
        };

        assessments.push(assessment);
        questionBank.set(assessment.id, []);

        return { ...assessment };
    },

    async getAssessment(assessmentId) {
        requireTrainer();

        const assessment = requireAssessment(assessmentId);

        return {
            assessment: { ...assessment },
            questions: getActiveQuestions(assessmentId)
                .map(toTrainerQuestionDetail)
        };
    },

    async updateAssessment(assessmentId, data) {
        requireTrainer();

        const assessment = requireDraftAssessment(
            assessmentId
        );

        const validatedData = validateAssessmentData(data);

        assessment.title = validatedData.title;
        assessment.description = validatedData.description;
        assessment.passingPercentage =
            validatedData.passingPercentage;

        return { ...assessment };
    },

    async deleteAssessment(assessmentId) {
        requireTrainer();

        const assessment = requireDraftAssessment(
            assessmentId
        );

        deletedAssessmentIds.add(assessment.id);
    },

    async addQuestion(assessmentId, data) {
        requireTrainer();

        requireDraftAssessment(assessmentId);

        const validatedData = validateQuestionData(data);

        const questions = questionBank.get(assessmentId);

        const question = {
            id: nextQuestionId++,
            questionText: validatedData.questionText,
            points: validatedData.points,
            displayOrder: validatedData.displayOrder,
            options: []
        };

        questions.push(question);

        return toQuestionResponse(
            assessmentId,
            question
        );
    },

    async getQuestions(assessmentId) {
        requireTrainer();

        requireAssessment(assessmentId);

        return getActiveQuestions(assessmentId)
            .sort(compareByDisplayOrderAndId)
            .map(question =>
                toQuestionResponse(assessmentId, question)
            );
    },

    async updateQuestion(questionId, data) {
        requireTrainer();

        const { assessmentId, question } =
            requireQuestion(questionId);

        requireDraftAssessment(assessmentId);

        const validatedData = validateQuestionData(data);

        question.questionText = validatedData.questionText;
        question.points = validatedData.points;
        question.displayOrder = validatedData.displayOrder;

        return toQuestionResponse(
            assessmentId,
            question
        );
    },

    async deleteQuestion(questionId) {
        requireTrainer();

        const { assessmentId, question } =
            requireQuestion(questionId);

        requireDraftAssessment(assessmentId);

        deletedQuestionIds.add(question.id);
    },

    async addOption(questionId, data) {
        requireTrainer();

        const { assessmentId, question } =
            requireQuestion(questionId);

        requireDraftAssessment(assessmentId);

        const validatedData = validateOptionData(data);

        if (validatedData.correct && getActiveOptions(question).some(option => option.correct)) {
            throw new Error("A question can have only one correct answer. Unmark the existing correct answer first.");
        }

        const option = {
            id: nextOptionId++,
            optionText: validatedData.optionText,
            correct: validatedData.correct,
            displayOrder: validatedData.displayOrder
        };

        question.options.push(option);

        return toOptionResponse(questionId, option);
    },

    async getOptions(questionId) {
        requireTrainer();

        const { question } = requireQuestion(questionId);

        return getActiveOptions(question)
            .sort(compareByDisplayOrderAndId)
            .map(option =>
                toOptionResponse(questionId, option)
            );
    },

    async updateOption(optionId, data) {
        requireTrainer();

        const { assessmentId, question, option } =
            requireOption(optionId);

        requireDraftAssessment(assessmentId);

        const validatedData = validateOptionData(data);

        if (validatedData.correct && getActiveOptions(question).some(existing => existing.id !== optionId && existing.correct)) {
            throw new Error("A question can have only one correct answer. Unmark the existing correct answer first.");
        }

        option.optionText = validatedData.optionText;
        option.correct = validatedData.correct;
        option.displayOrder = validatedData.displayOrder;

        return toOptionResponse(question.id, option);
    },

    async deleteOption(optionId) {
        requireTrainer();

        const { assessmentId, option } =
            requireOption(optionId);

        requireDraftAssessment(assessmentId);

        deletedOptionIds.add(option.id);
    },

    async publishAssessment(assessmentId) {
        requireTrainer();

        const assessment = requireAssessment(assessmentId);

        if (assessment.status !== "DRAFT") {
            throw new Error(
                "Only draft assessments can be published."
            );
        }

        validateAssessmentForPublication(assessmentId);

        assessment.status = "PUBLISHED";

        return { ...assessment };
    },

    async closeAssessment(assessmentId) {
        requireTrainer();

        const assessment = requireAssessment(assessmentId);

        if (assessment.status !== "PUBLISHED") {
            throw new Error(
                "Only published assessments can be closed."
            );
        }

        assessment.status = "CLOSED";

        return { ...assessment };
    },
};
