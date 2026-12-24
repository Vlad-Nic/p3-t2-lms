import { apiClient } from "../../../services/apiClient.js";

// UI adapters keep presentation fields separate from the P3 wire DTOs.
export function questionView(q) {
    return {
        ...q, questionText: q.prompt, displayOrder: q.position,
        options: q.options.map((o, i) => ({
            ...o, optionText: o.text, displayOrder: i + 1,
            ...(q.correctAnswers ? { correct: q.correctAnswers.includes(o.id) } : {})
        }))
    };
}

export function questionRequest(q) {
    const options = q.options.map(o => ({
        id: o.id ?? crypto.randomUUID(),
        text: o.optionText
    }));
    return {
        position: q.displayOrder, prompt: q.questionText,
        type: q.type ?? "SINGLE_CHOICE", points: q.points, options,
        correctAnswers: options.filter((_, i) => q.options[i].correct).map(o => o.id)
    };
}

function detailView(detail) {
    return { ...detail, questions: detail.questions.map(questionView) };
}

export function attemptView(a) {
    return { ...a, percentage: a.maxScore > 0 ? a.score * 100 / a.maxScore : 0 };
}

export function resultView(a) {
    return { attempt: attemptView(a), answers: a.answers.map(answer => ({
        ...answer, id: answer.questionId,
        selectedOptionText: answer.selectedOptionTexts.join(", ")
    })) };
}

export const assessmentApi = {
    createAssessment: (courseId, data) => apiClient.post(`/courses/${courseId}/assessments`, data),
    getCourseAssessments: courseId => apiClient.get(`/courses/${courseId}/assessments`),
    async getAssessment(id) { return detailView(await apiClient.get(`/assessments/${id}`)); },
    updateAssessment: (id, data) => apiClient.put(`/assessments/${id}`, data),
    deleteAssessment: id => apiClient.delete(`/assessments/${id}`),
    publishAssessment: id => apiClient.post(`/assessments/${id}/publish`),
    closeAssessment: id => apiClient.post(`/assessments/${id}/close`),
    async addQuestion(id, data) {
        return questionView(await apiClient.post(`/assessments/${id}/questions`, questionRequest(data)));
    },
    async getQuestions(id) { return (await apiClient.get(`/assessments/${id}/questions`)).map(questionView); },
    async updateQuestion(id, data) {
        return questionView(await apiClient.put(`/questions/${id}`, questionRequest(data)));
    },
    deleteQuestion: id => apiClient.delete(`/questions/${id}`),
    async getAssessmentResults(id) { return (await apiClient.get(`/assessments/${id}/results`)).map(attemptView); },
    getPublishedAssessments: courseId => apiClient.get(`/courses/${courseId}/learner-assessments`),
    async getLearnerAssessment(id) { return detailView(await apiClient.get(`/learner-assessments/${id}`)); },
    async submitAssessment(id, answers) {
        return resultView(await apiClient.post(`/assessments/${id}/attempts`, {
            answers: answers.map(a => ({
                questionId: a.questionId,
                selectedOptionIds: a.selectedOptionIds ?? [a.selectedOptionId]
            }))
        }));
    },
    async getMyAttempts() { return (await apiClient.get("/attempts")).map(attemptView); },
    async getAttemptDetails(id) { return resultView(await apiClient.get(`/attempts/${id}`)); },
    async approveQuestion(id) { return questionView(await apiClient.post(`/questions/${id}/approve`)); }
};
