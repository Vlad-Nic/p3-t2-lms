import { expect, request, test } from "@playwright/test";
import { API_URL, JAVA_CATEGORY, SEED, apiAs, ok, uuid } from "./api.js";

const POLL = { timeout: 45_000, intervals: [500, 1000, 2000] };
const CONTENT_READY = process.env.E2E_CONTENT_READY === "true";
const CONTENT_BLOCKED = "content-service never fills course_ref, so modules and lessons cannot be created yet; "
    + "set E2E_CONTENT_READY=true once it consumes CoursePublished";

test.describe.serial("P3 journeys through the gateway", () => {
    let trainer;
    let learner;
    let courseId;
    let enrollmentId;
    let lessonId;
    let assessmentId;

    test.beforeAll(async () => {
        trainer = await apiAs(SEED.trainer);
        learner = await apiAs(SEED.learner);
    });

    test.afterAll(async () => {
        await trainer?.api.dispose();
        await learner?.api.dispose();
    });

    test("1. a new user registers and logs in", async () => {
        const email = `e2e-${Date.now()}@lms.local`;
        const anonymous = await request.newContext({ baseURL: API_URL });
        await ok(await anonymous.post("/api/v1/auth/register", {
            data: { email, password: "E2e-password-1", firstName: "Play", lastName: "Wright" },
        }));
        await anonymous.dispose();

        const user = await apiAs(email, "E2e-password-1");
        const me = await ok(await user.api.get("/api/v1/users/me"));
        expect(me.email).toBe(email);
        await user.api.dispose();
    });

    test("2. a trainer creates and publishes a course that learners can see", async () => {
        const course = await ok(await trainer.api.post("/api/v1/courses", {
            data: {
                title: `E2E Course ${Date.now()}`,
                description: "Created by the P3 Playwright journeys.",
                categoryId: JAVA_CATEGORY,
                level: "BEGINNER",
            },
        }));
        courseId = course.id;

        await ok(await trainer.api.patch(`/api/v1/courses/${courseId}/publish`));
        const seen = await ok(await learner.api.get(`/api/v1/courses/${courseId}`));
        expect(seen.status).toBe("PUBLISHED");

    });

    test("2b. the trainer adds a module and lesson to the published course", async () => {
        test.fixme(!CONTENT_READY, CONTENT_BLOCKED);
        let module;
        await expect.poll(async () => {
            const created = await trainer.api.post(`/api/v1/courses/${courseId}/modules`, {
                data: { title: "Module 1", description: "Only module", createdBy: trainer.id },
            });
            if (created.ok()) {
                module = await created.json();
            }
            return created.ok();
        }, POLL).toBe(true);
        const lesson = await ok(await trainer.api.post(`/api/v1/modules/${module.id}/lessons`, {
            data: { title: "Lesson 1", description: "Only lesson", required: true, createdBy: trainer.id },
        }));
        lessonId = lesson.id;
    });

    test("3. a learner enrolls and the saga confirms it", async () => {
        const requested = await ok(await learner.api.post(`/api/v1/courses/${courseId}/enrollments`), [200, 201, 202]);
        enrollmentId = requested.enrollmentId;

        await expect.poll(async () => {
            const mine = await learner.api.get(`/api/v1/enrollments/${enrollmentId}`);
            return mine.ok() ? (await mine.json()).status : `HTTP ${mine.status()}`;
        }, POLL).toBe("CONFIRMED");
    });

    test("4. the learner passes the course assessment", async () => {
        const assessment = await ok(await trainer.api.post(`/api/v1/courses/${courseId}/assessments`, {
            data: { title: "Final check", description: "One question", passingPercentage: 50 },
        }));
        assessmentId = assessment.id;
        const yes = uuid();
        const no = uuid();
        await ok(await trainer.api.post(`/api/v1/assessments/${assessmentId}/questions`, {
            data: {
                position: 1, prompt: "Is Kafka a message broker?", type: "TRUE_FALSE", points: 1,
                options: [{ id: yes, text: "True" }, { id: no, text: "False" }], correctAnswers: [yes],
            },
        }));
        await ok(await trainer.api.post(`/api/v1/assessments/${assessmentId}/publish`));

        const questions = await ok(await learner.api.get(`/api/v1/learner-assessments/${assessmentId}`));
        const question = (questions.questions ?? questions)[0];
        const attempt = await ok(await learner.api.post(`/api/v1/assessments/${assessmentId}/attempts`, {
            data: { answers: [{ questionId: question.id, selectedOptionIds: [yes] }] },
        }));
        expect(attempt.passed).toBe(true);
    });

    test("4b. the learner completes the lesson and the enrollment becomes COMPLETED", async () => {
        test.fixme(!CONTENT_READY, CONTENT_BLOCKED);
        await ok(await learner.api.post(`/api/v1/learners/${learner.id}/lessons/${lessonId}/complete`));
        await expect.poll(async () => {
            const mine = await learner.api.get(`/api/v1/enrollments/${enrollmentId}`);
            return mine.ok() ? (await mine.json()).status : `HTTP ${mine.status()}`;
        }, POLL).toBe("COMPLETED");
    });

    test("5. the learner reviews the completed course", async () => {
        test.fixme(!CONTENT_READY, CONTENT_BLOCKED);
        await expect.poll(async () => {
            const posted = await learner.api.post(`/api/v1/enrollments/${enrollmentId}/reviews`, {
                data: { rating: 5, comment: "Great end-to-end course" },
            });
            return posted.status();
        }, POLL).toBe(201);

        const rating = await ok(await learner.api.get(`/api/v1/courses/${courseId}/rating`));
        expect(rating.reviewCount).toBe(1);
        expect(rating.averageRating).toBe(5);
    });

    test("6. notifications arrive for the learner and the trainer", async () => {
        const typesFor = async (user) => {
            const page = await ok(await user.api.get("/api/v1/notifications?size=100"));
            return page.content.map((n) => n.type);
        };
        await expect.poll(() => typesFor(learner), POLL)
            .toEqual(expect.arrayContaining(["ENROLLMENT_CONFIRMED", "ASSESSMENT_GRADED"]));
        if (CONTENT_READY) {
            await expect.poll(() => typesFor(trainer), POLL)
                .toEqual(expect.arrayContaining(["REVIEW_POSTED"]));
        }
    });
});
