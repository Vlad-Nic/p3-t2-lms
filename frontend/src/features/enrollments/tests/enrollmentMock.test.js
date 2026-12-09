jest.mock("../../identity/services/session.js", () => ({
    loadSession: jest.fn()
}));

describe("enrollmentMock", () => {
    let enrollmentMock;
    let loadSession;

    const learnerId = 1;
    const courseId = 101;

    beforeEach(() => {
        jest.resetModules();

        ({ loadSession } = require(
            "../../identity/services/session.js"
        ));

        ({ enrollmentMock } = require(
            "../mocks/enrollmentMock.js"
        ));

        loadSession.mockReturnValue({
            user: {
                id: learnerId,
                roles: ["LEARNER"]
            }
        });
    });

    test("creates an active enrollment for the current learner", async () => {
        const enrollment = await enrollmentMock.enroll(courseId);

        expect(enrollment).toEqual({
            id: 1,
            learnerId,
            courseId,
            status: "ACTIVE",
            enrolledAt: expect.any(String)
        });
    });

    test("rejects duplicate active enrollments", async () => {
        await enrollmentMock.enroll(courseId);

        await expect(
            enrollmentMock.enroll(courseId)
        ).rejects.toThrow("You are already enrolled in this course.");

        const enrollments = await enrollmentMock.getEnrollments();

        expect(enrollments).toHaveLength(1);
    });

    test("allows a learner to enroll in different courses", async () => {
        const first = await enrollmentMock.enroll(101);
        const second = await enrollmentMock.enroll(102);

        expect(first.id).not.toBe(second.id);

        const enrollments = await enrollmentMock.getEnrollments();

        expect(enrollments).toHaveLength(2);
    });

    test("returns an empty list when the learner has no enrollments", async () => {
        await expect(
            enrollmentMock.getEnrollments()
        ).resolves.toEqual([]);
    });

    test("retrieves an enrollment owned by the current learner", async () => {
        const created = await enrollmentMock.enroll(courseId);

        const retrieved = await enrollmentMock.getEnrollment(
            created.id
        );

        expect(retrieved).toEqual(created);
    });

    test("cancels an enrollment without deleting its record", async () => {
        const created = await enrollmentMock.enroll(courseId);

        await enrollmentMock.cancelEnrollment(created.id);

        const cancelled = await enrollmentMock.getEnrollment(
            created.id
        );

        expect(cancelled.status).toBe("CANCELLED");
        expect(cancelled.id).toBe(created.id);
        expect(cancelled.enrolledAt).toBe(created.enrolledAt);
    });

    test("excludes cancelled enrollments from the learner's list", async () => {
        const first = await enrollmentMock.enroll(101);
        const second = await enrollmentMock.enroll(102);

        await enrollmentMock.cancelEnrollment(first.id);

        const enrollments = await enrollmentMock.getEnrollments();

        expect(enrollments).toEqual([second]);
    });

    test("reactivates a cancelled enrollment while preserving its history", async () => {
        const original = await enrollmentMock.enroll(courseId);

        await enrollmentMock.cancelEnrollment(original.id);

        const reactivated = await enrollmentMock.enroll(courseId);

        expect(reactivated).toEqual({
            ...original,
            status: "ACTIVE"
        });

        const enrollments = await enrollmentMock.getEnrollments();

        expect(enrollments).toHaveLength(1);
    });

    test("returns only enrollments belonging to the current learner", async () => {
        await enrollmentMock.enroll(101);

        loadSession.mockReturnValue({
            user: {
                id: 2,
                roles: ["LEARNER"]
            }
        });

        const second = await enrollmentMock.enroll(102);

        const enrollments = await enrollmentMock.getEnrollments();

        expect(enrollments).toEqual([second]);
        expect(enrollments[0].learnerId).toBe(2);
    });

    test("allows different learners to enroll in the same course", async () => {
        const first = await enrollmentMock.enroll(courseId);

        loadSession.mockReturnValue({
            user: {
                id: 2,
                roles: ["LEARNER"]
            }
        });

        const second = await enrollmentMock.enroll(courseId);

        expect(second.id).not.toBe(first.id);
        expect(second.courseId).toBe(first.courseId);
        expect(second.learnerId).toBe(2);
    });

    test("rejects enrollment when no user is authenticated", async () => {
        loadSession.mockReturnValue(null);

        await expect(
            enrollmentMock.enroll(courseId)
        ).rejects.toThrow();
    });

    test("rejects enrollment listing when no user is authenticated", async () => {
        loadSession.mockReturnValue(null);

        await expect(
            enrollmentMock.getEnrollments()
        ).rejects.toThrow();
    });

    test("rejects individual enrollment retrieval without authentication", async () => {
        const created = await enrollmentMock.enroll(courseId);

        loadSession.mockReturnValue(null);

        await expect(
            enrollmentMock.getEnrollment(created.id)
        ).rejects.toThrow();
    });

    test("rejects enrollment cancellation without authentication", async () => {
        const created = await enrollmentMock.enroll(courseId);

        loadSession.mockReturnValue(null);

        await expect(
            enrollmentMock.cancelEnrollment(created.id)
        ).rejects.toThrow();
    });

    test("rejects enrollment by a trainer without the learner role", async () => {
        loadSession.mockReturnValue({
            user: {
                id: 2,
                roles: ["TRAINER"]
            }
        });

        await expect(
            enrollmentMock.enroll(courseId)
        ).rejects.toThrow("An active learner account is required.");
    });

    test("rejects enrollment by an administrator without the learner role", async () => {
        loadSession.mockReturnValue({
            user: {
                id: 3,
                roles: ["ADMIN"]
            }
        });

        await expect(
            enrollmentMock.enroll(courseId)
        ).rejects.toThrow("An active learner account is required.");
    });

    test("allows enrollment when a multi-role user has the learner role", async () => {
        loadSession.mockReturnValue({
            user: {
                id: learnerId,
                roles: ["TRAINER", "LEARNER"]
            }
        });

        const enrollment = await enrollmentMock.enroll(courseId);

        expect(enrollment.learnerId).toBe(learnerId);
        expect(enrollment.status).toBe("ACTIVE");
    });

    test("rejects retrieval of another learner's enrollment", async () => {
        const created = await enrollmentMock.enroll(courseId);

        loadSession.mockReturnValue({
            user: {
                id: 2,
                roles: ["LEARNER"]
            }
        });

        await expect(
            enrollmentMock.getEnrollment(created.id)
        ).rejects.toThrow("You do not own this enrollment.");
    });

    test("rejects cancellation of another learner's enrollment", async () => {
        const created = await enrollmentMock.enroll(courseId);

        loadSession.mockReturnValue({
            user: {
                id: 2,
                roles: ["LEARNER"]
            }
        });

        await expect(
            enrollmentMock.cancelEnrollment(created.id)
        ).rejects.toThrow("You do not own this enrollment.");
    });

    test("rejects retrieval of a nonexistent enrollment", async () => {
        await expect(
            enrollmentMock.getEnrollment(999)
        ).rejects.toThrow("Enrollment not found.");
    });

    test("rejects cancellation of a nonexistent enrollment", async () => {
        await expect(
            enrollmentMock.cancelEnrollment(999)
        ).rejects.toThrow("Enrollment not found.");
    });

    test("returns a defensive copy when creating an enrollment", async () => {
        const created = await enrollmentMock.enroll(courseId);

        created.status = "CANCELLED";

        const stored = await enrollmentMock.getEnrollment(created.id);

        expect(stored.status).toBe("ACTIVE");
    });

    test("returns a defensive copy when retrieving an enrollment", async () => {
        const created = await enrollmentMock.enroll(courseId);

        const retrieved = await enrollmentMock.getEnrollment(created.id);

        retrieved.status = "CANCELLED";

        const stored = await enrollmentMock.getEnrollment(created.id);

        expect(stored.status).toBe("ACTIVE");
    });

    test("returns defensive copies when listing enrollments", async () => {
        const created = await enrollmentMock.enroll(courseId);

        const enrollments = await enrollmentMock.getEnrollments();

        enrollments[0].status = "CANCELLED";
        enrollments.length = 0;

        const stored = await enrollmentMock.getEnrollment(created.id);

        expect(stored.status).toBe("ACTIVE");

        await expect(
            enrollmentMock.getEnrollments()
        ).resolves.toHaveLength(1);
    });

    test("returns a defensive copy when reactivating an enrollment", async () => {
        const original = await enrollmentMock.enroll(courseId);

        await enrollmentMock.cancelEnrollment(original.id);

        const reactivated = await enrollmentMock.enroll(courseId);

        reactivated.status = "CANCELLED";

        const stored = await enrollmentMock.getEnrollment(original.id);

        expect(stored.status).toBe("ACTIVE");
    });

    test("rejects enrollment when the authenticated user has no roles", async () => {
        loadSession.mockReturnValue({
            user: {
                id: learnerId
            }
        });

        await expect(
            enrollmentMock.enroll(courseId)
        ).rejects.toThrow("An active learner account is required.");
    });

    test("rejects enrollment when the session has no user ID", async () => {
        loadSession.mockReturnValue({
            user: {
                roles: ["LEARNER"]
            }
        });

        await expect(
            enrollmentMock.enroll(courseId)
        ).rejects.toThrow();
    });
});