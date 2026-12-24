import { apiClient } from "../../../services/apiClient.js";
import { getCourse } from
    "../../courses/services/courseApi.js";

import { demoCourses } from
    "../mocks/enrollmentMock.js";

function createFallbackCourse(courseId) {
    return {
        id: courseId,
        title: `Course #${courseId}`,
        category: "COURSE",
        description: "Your enrolled course.",
    };
}

function hasNonBlankText(value) {
    return (
        typeof value === "string" &&
        value.trim() !== ""
    );
}

function isValidCourseMetadata(course, courseId) {
    return (
        course !== null &&
        typeof course === "object" &&
        String(course.id) === String(courseId) &&
        hasNonBlankText(course.title) &&
        typeof course.description === "string"
    );
}

export function mapCourseMetadata(course, courseId) {
    return {
        id: courseId,
        title: course.title,
        category: hasNonBlankText(course.category?.name)
            ? course.category.name
            : hasNonBlankText(course.categoryName)
                ? course.categoryName
                : "COURSE",
        description: course.description,
    };
}

async function loadCourseMetadata(courseId) {
    try {
        const course = typeof courseId === "string" && courseId.includes("-")
            ? await apiClient.get(`/courses/${courseId}`)
            : await getCourse(courseId);

        if (!isValidCourseMetadata(course, courseId)) {
            return createFallbackCourse(courseId);
        }

        return mapCourseMetadata(course, courseId);
    } catch {
        return createFallbackCourse(courseId);
    }
}

export async function loadEnrollmentCourses(
    enrollments,
    useMockApi
) {
    if (useMockApi) {
        return demoCourses.map(course => ({
            ...course,
        }));
    }

    const courseIds = [
        ...new Set(
            enrollments.map(
                enrollment => enrollment.courseId
            )
        ),
    ];

    return Promise.all(
        courseIds.map(loadCourseMetadata)
    );
}