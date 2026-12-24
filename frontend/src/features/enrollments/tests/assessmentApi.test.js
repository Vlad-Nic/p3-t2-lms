import { assessmentApi, questionRequest } from "../services/assessmentApi.js";
import { apiClient } from "../../../services/apiClient.js";
jest.mock("../../../services/apiClient.js", () => ({ apiClient: { get: jest.fn(), post: jest.fn(), put: jest.fn(), delete: jest.fn() } }));
const course = "21000000-0000-4000-8000-000000000001";
const id = "11111111-1111-4111-8111-111111111111";
const a = "22222222-2222-4222-8222-222222222222";
const b = "33333333-3333-4333-8333-333333333333";
const question = { id, position: 1, prompt: "Select both", type: "MULTI_CHOICE", points: 10, options: [{ id: a, text: "A" }, { id: b, text: "B" }], correctAnswers: [a,b] };
const attempt = { id, score: 5, maxScore: 10, passed: false, answers: [{ questionId: id, questionText: "Select both", selectedOptionIds: [a,b], selectedOptionTexts: ["A","B"], awardedPoints: 5, maxPoints: 10 }] };
beforeEach(() => jest.resetAllMocks());
test.each([
 ["createAssessment","post",[course,{}],"/courses/"+course+"/assessments",{}],
 ["getCourseAssessments","get",[course],"/courses/"+course+"/assessments",undefined],
 ["updateAssessment","put",[id,{}],"/assessments/"+id,{}],
 ["deleteAssessment","delete",[id],"/assessments/"+id,undefined],
 ["publishAssessment","post",[id],"/assessments/"+id+"/publish",undefined],
 ["closeAssessment","post",[id],"/assessments/"+id+"/close",undefined],
 ["getPublishedAssessments","get",[course],"/courses/"+course+"/learner-assessments",undefined],
 ["deleteQuestion","delete",[id],"/questions/"+id,undefined]
])("%s uses the P3 route and preserves errors", async (method,http,args,path,body) => {
 apiClient[http].mockResolvedValueOnce([]);
 await expect(assessmentApi[method](...args)).resolves.toEqual([]);
 expect(apiClient[http]).toHaveBeenCalledWith(...(body === undefined ? [path] : [path,body]));
 const error = new Error("Request failed"); apiClient[http].mockRejectedValueOnce(error);
 await expect(assessmentApi[method](...args)).rejects.toBe(error);
});
test("adapts the flat trainer detail and atomically updates all options and keys", async () => {
 apiClient.get.mockResolvedValue({ assessment: { id }, questions: [question] });
 const detail = await assessmentApi.getAssessment(id);
 expect(detail.questions[0].options[0]).toMatchObject({ id: a, optionText: "A", correct: true });
 apiClient.put.mockResolvedValue(question);
 await assessmentApi.updateQuestion(id, detail.questions[0]);
 expect(apiClient.put).toHaveBeenCalledWith("/questions/"+id, { position:1,prompt:"Select both",type:"MULTI_CHOICE",points:10,options:question.options,correctAnswers:[a,b] });
 apiClient.post.mockResolvedValue(question);
 await assessmentApi.addQuestion(id, detail.questions[0]);
 expect(apiClient.post).toHaveBeenCalledWith("/assessments/"+id+"/questions", questionRequest(detail.questions[0]));
});
test("generates UUIDs for new options and references the same ID in the key", () => {
 const data = questionRequest({displayOrder:1,questionText:"Q",points:1,options:[{optionText:"A",correct:true}]});
 expect(data.options[0].id).toMatch(/^[a-f0-9-]{36}$/i);
 expect(data.correctAnswers).toEqual([data.options[0].id]);
});
test("learner details have no correct-answer flags", async () => {
 const { correctAnswers, ...learnerQuestion } = question;
 apiClient.get.mockResolvedValue({ assessment: { id }, questions: [learnerQuestion] });
 const detail = await assessmentApi.getLearnerAssessment(id);
 expect(apiClient.get).toHaveBeenCalledWith("/learner-assessments/"+id);
 expect(detail.questions[0].options[0]).not.toHaveProperty("correct");
});
test("submits multiple answer IDs and adapts recorded result", async () => {
 apiClient.post.mockResolvedValue(attempt);
 const result = await assessmentApi.submitAssessment(id,[{questionId:id,selectedOptionIds:[a,b]}]);
 expect(apiClient.post).toHaveBeenCalledWith("/assessments/"+id+"/attempts",{answers:[{questionId:id,selectedOptionIds:[a,b]}]});
 expect(result.attempt.percentage).toBe(50);
 expect(result.answers[0].selectedOptionText).toBe("A, B");
 await assessmentApi.submitAssessment(id,[{questionId:id,selectedOptionId:a}]);
 expect(apiClient.post).toHaveBeenLastCalledWith("/assessments/"+id+"/attempts",{answers:[{questionId:id,selectedOptionIds:[a]}]});
});
test("reads full attempt history and trainer results", async () => {
 apiClient.get.mockResolvedValueOnce([attempt]).mockResolvedValueOnce(attempt).mockResolvedValueOnce([attempt]);
 expect((await assessmentApi.getMyAttempts())[0].percentage).toBe(50);
 expect((await assessmentApi.getAttemptDetails(id)).answers[0].selectedOptionText).toBe("A, B");
 expect((await assessmentApi.getAssessmentResults(id))[0].answers).toEqual(attempt.answers);
 expect(apiClient.get.mock.calls).toEqual([["/attempts"],["/attempts/"+id],["/assessments/"+id+"/results"]]);
});
