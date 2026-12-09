import { apiClient } from "../../../services/apiClient.js";

export const assessmentApi = {

    // Trainer operations

    createAssessment(courseId, data) {
        return apiClient.post(
            `/courses/${courseId}/assessments`,
            data
        );
    },

    getCourseAssessments(courseId) {
        return apiClient.get(
            `/courses/${courseId}/assessments`
        );
    },

    async getAssessment(assessmentId) {
        const detail = await apiClient.get(
            `/assessments/${assessmentId}`
        );

        // Trainer DTO nests QuestionResponse beside its answer options.
        // Keep the same flat question shape used by the M4 mock and UI.
        return {
            ...detail,
            questions: detail.questions.map(({ question, options }) => ({
                ...question,
                options
            }))
        };
    },

    updateAssessment(assessmentId, data) {
        return apiClient.put(
            `/assessments/${assessmentId}`,
            data
        );
    },

    deleteAssessment(assessmentId) {
        return apiClient.delete(
            `/assessments/${assessmentId}`
        );
    },

    publishAssessment(assessmentId) {
        return apiClient.post(
            `/assessments/${assessmentId}/publish`
        );
    },

    closeAssessment(assessmentId) {
        return apiClient.post(
            `/assessments/${assessmentId}/close`
        );
    },

    // Question operations

    addQuestion(assessmentId, data) {
        return apiClient.post(
            `/assessments/${assessmentId}/questions`,
            data
        );
    },

    getQuestions(assessmentId) {
        return apiClient.get(
            `/assessments/${assessmentId}/questions`
        );
    },

    updateQuestion(questionId, data) {
        return apiClient.put(
            `/questions/${questionId}`,
            data
        );
    },

    deleteQuestion(questionId) {
        return apiClient.delete(
            `/questions/${questionId}`
        );
    },

    // Option operations

    addOption(questionId, data) {
        return apiClient.post(
            `/questions/${questionId}/options`,
            data
        );
    },

    getOptions(questionId) {
        return apiClient.get(
            `/questions/${questionId}/options`
        );
    },

    updateOption(optionId, data) {
        return apiClient.put(
            `/options/${optionId}`,
            data
        );
    },

    deleteOption(optionId) {
        return apiClient.delete(
            `/options/${optionId}`
        );
    },

    // Trainer and administrator result operations

    getAssessmentResults(assessmentId) {
        return apiClient.get(
            `/assessments/${assessmentId}/results`
        );
    },

    getLearnerAssessmentResults(assessmentId, learnerId) {
        return apiClient.get(
            `/assessments/${assessmentId}/results/learners/${learnerId}`
        );
    },

    getResultDetails(attemptId) {
        return apiClient.get(
            `/results/${attemptId}`
        );
    },

    // Learner operations

    getPublishedAssessments(courseId) {
        return apiClient.get(
            `/courses/${courseId}/learner-assessments`
        );
    },

    getLearnerAssessment(assessmentId) {
        return apiClient.get(
            `/learner-assessments/${assessmentId}`
        );
    },

    submitAssessment(assessmentId, answers) {
        return apiClient.post(
            `/assessments/${assessmentId}/attempts`,
            { answers }
        );
    },

    getAssessmentAttempts(assessmentId) {
        return apiClient.get(
            `/assessments/${assessmentId}/attempts`
        );
    },

    getMyAttempts() {
        return apiClient.get("/attempts");
    },

    getAttemptDetails(attemptId) {
        return apiClient.get(`/attempts/${attemptId}`);
    }
};