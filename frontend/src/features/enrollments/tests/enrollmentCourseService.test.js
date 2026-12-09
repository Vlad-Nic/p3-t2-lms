import { loadEnrollmentCourses } from
    "../services/enrollmentCourseService.js";

import { getCourse } from
    "../../courses/services/courseApi.js";

import { demoCourses } from
    "../mocks/enrollmentMock.js";

jest.mock("../../courses/services/courseApi.js", () => ({
    getCourse: jest.fn(),
}));

describe("enrollmentCourseService", () => {
    const enrollment = {
        id: 25,
        courseId: 101,
        learnerId: 10,
        status: "ACTIVE",
    };

    const course = {
        id: 101,
        title: "Introduction to Java",
        description: "Learn Java programming.",
        categoryName: "Development",
    };

    const fallbackCourse = {
        id: 101,
        title: "Course #101",
        category: "COURSE",
        description: "Your enrolled course.",
    };

    beforeEach(() => {
        jest.resetAllMocks();

        getCourse.mockResolvedValue(course);
    });

    describe("mock mode", () => {
        test("returns the sample catalogue without enrollments", async () => {
            const result = await loadEnrollmentCourses(
                [],
                true
            );

            expect(result).toEqual(demoCourses);
        });

        test("returns the sample catalogue with enrollments", async () => {
            const result = await loadEnrollmentCourses(
                [enrollment],
                true
            );

            expect(result).toEqual(demoCourses);
        });

        test("does not call the course API in mock mode", async () => {
            await loadEnrollmentCourses(
                [enrollment],
                true
            );

            expect(getCourse).not.toHaveBeenCalled();
        });

        test("returns defensive copies of sample courses", async () => {
            const result = await loadEnrollmentCourses(
                [],
                true
            );

            expect(result).not.toBe(demoCourses);

            expect(result[0]).not.toBe(demoCourses[0]);

            result[0].title = "Changed title";

            expect(demoCourses[0].title)
                .not.toBe("Changed title");
        });
    });

    describe("real API mode", () => {
        test("returns an empty array without enrollments", async () => {
            const result = await loadEnrollmentCourses(
                [],
                false
            );

            expect(result).toEqual([]);

            expect(getCourse).not.toHaveBeenCalled();
        });

        test("retrieves course details using the course ID", async () => {
            await loadEnrollmentCourses(
                [enrollment],
                false
            );

            expect(getCourse).toHaveBeenCalledTimes(1);

            expect(getCourse).toHaveBeenCalledWith(101);
        });

        test("maps course metadata into the EnrollmentCard contract", async () => {
            const result = await loadEnrollmentCourses(
                [enrollment],
                false
            );

            expect(result).toEqual([
                {
                    id: 101,
                    title: "Introduction to Java",
                    description: "Learn Java programming.",
                    category: "Development",
                },
            ]);
        });

        test.each([
            undefined,
            null,
            "",
            "   ",
            42,
        ])(
            "uses a fallback category for %p",
            async categoryName => {
                getCourse.mockResolvedValue({
                    ...course,
                    categoryName,
                });

                const result =
                    await loadEnrollmentCourses(
                        [enrollment],
                        false
                    );

                expect(result[0].category).toBe("COURSE");
            }
        );

        test("uses the nested M2 category name in real course details", async () => {
            getCourse.mockResolvedValue({ ...course, categoryName: undefined, category: { id: 1, name: "Real category" } });
            const result = await loadEnrollmentCourses([enrollment], false);
            expect(result[0].category).toBe("Real category");
        });

        test("preserves the enrollment course ID when the API returns a string ID", async () => {
            getCourse.mockResolvedValue({
                ...course,
                id: "101",
            });

            const result = await loadEnrollmentCourses(
                [enrollment],
                false
            );

            expect(result[0].id).toBe(101);
        });

        test("loads multiple distinct courses", async () => {
            getCourse
                .mockResolvedValueOnce(course)
                .mockResolvedValueOnce({
                    id: 102,
                    title: "Introduction to SQL",
                    description: "Learn relational databases.",
                    categoryName: "Data",
                });

            const result = await loadEnrollmentCourses(
                [
                    enrollment,
                    {
                        ...enrollment,
                        id: 26,
                        courseId: 102,
                    },
                ],
                false
            );

            expect(getCourse).toHaveBeenCalledTimes(2);

            expect(result.map(item => item.id))
                .toEqual([101, 102]);

            expect(result.map(item => item.title))
                .toEqual([
                    "Introduction to Java",
                    "Introduction to SQL",
                ]);
        });

        test("does not request duplicate course IDs", async () => {
            const result = await loadEnrollmentCourses(
                [
                    enrollment,
                    {
                        ...enrollment,
                        id: 26,
                    },
                ],
                false
            );

            expect(getCourse).toHaveBeenCalledTimes(1);

            expect(result).toHaveLength(1);
        });

        test("does not return the original API response object", async () => {
            const result = await loadEnrollmentCourses(
                [enrollment],
                false
            );

            expect(result[0]).not.toBe(course);

            result[0].title = "Changed title";

            expect(course.title)
                .toBe("Introduction to Java");
        });
    });

    describe("metadata failures", () => {
        test.each([
            403,
            404,
            500,
            0,
        ])(
            "preserves fallback course information after HTTP status %s",
            async status => {
                getCourse.mockRejectedValue(
                    Object.assign(
                        new Error("Course request failed."),
                        { status }
                    )
                );

                const result =
                    await loadEnrollmentCourses(
                        [enrollment],
                        false
                    );

                expect(result).toEqual([
                    fallbackCourse,
                ]);
            }
        );

        test("preserves fallback information after an unexpected rejection", async () => {
            getCourse.mockRejectedValue(null);

            const result = await loadEnrollmentCourses(
                [enrollment],
                false
            );

            expect(result).toEqual([fallbackCourse]);
        });

        test("preserves successful metadata when another course fails", async () => {
            getCourse
                .mockResolvedValueOnce(course)
                .mockRejectedValueOnce(
                    new Error("Course unavailable.")
                );

            const result = await loadEnrollmentCourses(
                [
                    enrollment,
                    {
                        ...enrollment,
                        id: 26,
                        courseId: 102,
                    },
                ],
                false
            );

            expect(result).toEqual([
                {
                    id: 101,
                    title: "Introduction to Java",
                    description: "Learn Java programming.",
                    category: "Development",
                },
                {
                    id: 102,
                    title: "Course #102",
                    category: "COURSE",
                    description: "Your enrolled course.",
                },
            ]);
        });

        test.each([
            null,
            undefined,
            {},
            { ...course, id: 999 },
            { ...course, title: "" },
            { ...course, title: "   " },
            { ...course, title: null },
            { ...course, description: null },
        ])(
            "uses fallback information for malformed metadata %p",
            async response => {
                getCourse.mockResolvedValue(response);

                const result =
                    await loadEnrollmentCourses(
                        [enrollment],
                        false
                    );

                expect(result).toEqual([
                    fallbackCourse,
                ]);
            }
        );
    });
});