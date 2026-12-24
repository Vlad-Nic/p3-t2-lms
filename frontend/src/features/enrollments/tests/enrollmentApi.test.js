import { enrollmentApi } from "../services/enrollmentApi.js";
import { apiClient } from "../../../services/apiClient.js";
jest.mock("../../../services/apiClient.js", () => ({ apiClient: { get: jest.fn(), post: jest.fn() } }));
const courseId = "21000000-0000-4000-8000-000000000001";
const enrollmentId = "11111111-1111-4111-8111-111111111111";
const pending = { enrollmentId, courseId, status:"PENDING", requestedAt:"2026-12-21T00:00:00Z", decidedAt:null };
beforeEach(() => jest.resetAllMocks());
test("preserves a pending POST and polls the enrollment UUID", async () => {
 apiClient.post.mockResolvedValue(pending);
 expect(await enrollmentApi.enroll(courseId)).toMatchObject({id:enrollmentId,status:"PENDING",enrolledAt:pending.requestedAt});
 expect(apiClient.post).toHaveBeenCalledWith("/courses/"+courseId+"/enrollments");
 apiClient.get.mockResolvedValue({...pending,status:"CONFIRMED",decidedAt:"2026-12-21T00:00:01Z"});
 expect(await enrollmentApi.getEnrollment(enrollmentId)).toMatchObject({status:"CONFIRMED",enrolledAt:"2026-12-21T00:00:01Z"});
 expect(apiClient.get).toHaveBeenCalledWith("/enrollments/"+enrollmentId);
});
test("preserves terminal states and rejection reasons", async () => {
 apiClient.get.mockResolvedValue([{...pending,status:"REJECTED",rejectionReason:"COURSE_NOT_PUBLISHED"},{...pending,status:"COMPLETED"}]);
 expect(await enrollmentApi.getEnrollments()).toEqual([expect.objectContaining({status:"REJECTED",rejectionReason:"COURSE_NOT_PUBLISHED"}),expect.objectContaining({status:"COMPLETED"})]);
 expect(apiClient.get).toHaveBeenCalledWith("/enrollments");
});
test("rejects invalid DTOs and propagates transport errors", async () => {
 apiClient.get.mockResolvedValueOnce({id:1,status:"ACTIVE"});
 await expect(enrollmentApi.getEnrollment(enrollmentId)).rejects.toThrow("Invalid enrollment response");
 apiClient.post.mockRejectedValueOnce(new Error("Already enrolled"));
 await expect(enrollmentApi.enroll(courseId)).rejects.toThrow("Already enrolled");
});
