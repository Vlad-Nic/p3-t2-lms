
import { enrollmentApi } from "../services/enrollmentApi.js";
import { apiClient } from "../../../services/apiClient.js";

jest.mock("../../../services/apiClient.js", () => ({
    apiClient: {
        get: jest.fn(),
        post: jest.fn(),
        delete: jest.fn()
    }
}));

beforeEach(() => {
    jest.resetAllMocks();
});

describe("enrollmentApi", () => {

    test("enrolls the learner in the specified course", async () => {
        const enrollment = {
            id: 1,
            learnerId: 10,
            courseId: 101,
            status: "ACTIVE",
            enrolledAt: "2026-12-04T12:00:00Z"
        };

        apiClient.post.mockResolvedValue(enrollment);

        const result = await enrollmentApi.enroll(101);

        expect(apiClient.post).toHaveBeenCalledTimes(1);

        expect(apiClient.post).toHaveBeenCalledWith(
            "/courses/101/enrollments"
        );

        expect(result).toEqual(enrollment);
    });

    test("retrieves the current learner's enrollments", async () => {
        const enrollments = [
            {
                id: 1,
                courseId: 101,
                status: "ACTIVE"
            },
            {
                id: 2,
                courseId: 102,
                status: "COMPLETED"
            }
        ];

        apiClient.get.mockResolvedValue(enrollments);

        const result = await enrollmentApi.getEnrollments();

        expect(apiClient.get).toHaveBeenCalledTimes(1);

        expect(apiClient.get).toHaveBeenCalledWith(
            "/enrollments"
        );

        expect(result).toEqual(enrollments);
    });

    test("returns an empty list when no enrollments exist", async () => {
        apiClient.get.mockResolvedValue([]);

        const result = await enrollmentApi.getEnrollments();

        expect(result).toEqual([]);
    });

    test("retrieves a specific enrollment by ID", async () => {
        const enrollment = {
            id: 7,
            courseId: 101,
            status: "ACTIVE"
        };

        apiClient.get.mockResolvedValue(enrollment);

        const result = await enrollmentApi.getEnrollment(7);

        expect(apiClient.get).toHaveBeenCalledTimes(1);

        expect(apiClient.get).toHaveBeenCalledWith(
            "/enrollments/7"
        );

        expect(result).toEqual(enrollment);
    });

    test("cancels the specified enrollment", async () => {
        apiClient.delete.mockResolvedValue(null);

        const result = await enrollmentApi.cancelEnrollment(7);

        expect(apiClient.delete).toHaveBeenCalledTimes(1);

        expect(apiClient.delete).toHaveBeenCalledWith(
            "/enrollments/7"
        );

        expect(result).toBeNull();
    });

    test("propagates enrollment creation errors", async () => {
        const error = new Error("Already enrolled");

        apiClient.post.mockRejectedValue(error);

        await expect(
            enrollmentApi.enroll(101)
        ).rejects.toBe(error);
    });

    test("propagates enrollment retrieval errors", async () => {
        const error = new Error("Unable to retrieve enrollments");

        apiClient.get.mockRejectedValue(error);

        await expect(
            enrollmentApi.getEnrollments()
        ).rejects.toBe(error);
    });

    test("propagates individual enrollment retrieval errors", async () => {
        const error = new Error("Enrollment not found");

        apiClient.get.mockRejectedValue(error);

        await expect(
            enrollmentApi.getEnrollment(999)
        ).rejects.toBe(error);
    });

    test("propagates enrollment cancellation errors", async () => {
        const error = new Error("Cancellation failed");

        apiClient.delete.mockRejectedValue(error);

        await expect(
            enrollmentApi.cancelEnrollment(7)
        ).rejects.toBe(error);
    });
});
