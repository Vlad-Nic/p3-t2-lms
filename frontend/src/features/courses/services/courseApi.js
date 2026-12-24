// HTTP boundary for Module 2. All requests go through the team's shared apiClient,
// so the bearer token, expired-session handling and automatic logout on 401 work
// the same way as the rest of the app. This file keeps only Module 2's own checks:
// ID/body/pagination validation before a request and response-shape validation after.
// No mock successes and no automatic write retries.
// Server endpoints/migrations and trusted JWT/team checks are still separate work.
import { apiClient as sharedApiClient } from "../../../services/apiClient.js";
import { ApiError } from "../../../services/apiError.js";

export class CourseApiError extends Error {
    constructor(status, code, message, fieldErrors = []) {
        super(message);
        this.name = "CourseApiError";
        this.status = status;
        this.code = code;
        this.fieldErrors = fieldErrors;
    }
}

// course-service (Project 3) uses UUIDs. Positive whole numbers are still accepted
// for the older Project 2 data used by the existing tests.
const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

function validId(value) {
    if (typeof value !== "string" && typeof value !== "number") return false;
    const text = String(value);
    return UUID.test(text) || (/^[1-9]\d*$/.test(text) && Number.isSafeInteger(Number(value)));
}

// course-service sends flat categoryId and categoryName. The pages read
// course.category, so build it here, in one place.
function toCourse(course) {
    if (course === null || typeof course !== "object" || !("categoryId" in course)) return course;
    return {
        ...course,
        category: course.categoryId ? { id: course.categoryId, name: course.categoryName } : null,
        // course-service has no soft delete, so a course it returns is active.
        isActive: course.isActive ?? true,
    };
}

function resourceId(value) {
    if (!validId(value)) {
        throw new CourseApiError(400, "INVALID_ID", "A positive, safe numeric ID is required.");
    }
    return String(value);
}

function isCourse(value) {
    return value !== null && typeof value === "object" &&
        validId(value.id) && typeof value.title === "string" &&
        value.title.trim().length > 0 && typeof value.description === "string";
}

function isCategory(value) {
    return value !== null && typeof value === "object" &&
        validId(value.id) && typeof value.name === "string" && value.name.trim().length > 0;
}

function invalidResponse() {
    return new CourseApiError(502, "INVALID_RESPONSE", "The server returned an invalid response.");
}

// The client is injectable so tests can pass a shared client with a fake fetch.
// Production code uses the single shared apiClient instance that AuthProvider
// registers its logout handler on.
export function createCourseApi({ client = sharedApiClient } = {}) {
    async function request(path, { method = "GET", body, noContent = false } = {}) {
        // Reject a bad payload before anything is sent to the server.
        if (body !== undefined && (body === null || typeof body !== "object" || Array.isArray(body))) {
            throw new CourseApiError(400, "INVALID_BODY", "A JSON object is required.");
        }

        let data;
        try {
            // The shared client adds Authorization from the saved session (expired
            // sessions are dropped) and calls the logout handler when the server answers 401.
            data = await client.request(path, body === undefined ? { method } : { method, body });
        } catch (error) {
            if (!(error instanceof ApiError)) {
                // fetch itself failed (offline, DNS, CORS): there is no HTTP status.
                throw new CourseApiError(0, "NETWORK_ERROR", "Unable to reach the server.");
            }
            const code = /^[A-Z][A-Z0-9_]{0,99}$/.test(error.code) ? error.code : "HTTP_ERROR";
            const fields = error.status === 400 && Array.isArray(error.fieldErrors)
                ? error.fieldErrors.filter((entry) =>
                    typeof entry?.field === "string" && typeof entry?.message === "string",
                ).map(({ field, message }) => ({ field, message }))
                : [];
            // Keep status/code for the pages, but never show raw backend messages, stack traces or SQL.
            throw new CourseApiError(error.status, code, "The request could not be completed.", fields);
        }

        // The shared client returns null for 204 No Content (and for an unreadable body).
        if (noContent) {
            if (data === null) return undefined;
            throw invalidResponse();
        }
        if (data === null) throw invalidResponse();
        return data;
    }

    async function courseRequest(path, options, expectedId) {
        const value = toCourse(await request(path, options));
        if (!isCourse(value) || (expectedId !== undefined && String(value.id) !== String(expectedId))) {
            throw invalidResponse();
        }
        return value;
    }

    async function categoryRequest(path, options, expectedId) {
        const value = await request(path, options);
        if (!isCategory(value) || (expectedId !== undefined && String(value.id) !== String(expectedId))) {
            throw invalidResponse();
        }
        return value;
    }

    async function readPage(path, { query = "", categoryId = "", page = 0, size = 20 } = {}, checkItem) {
        if (!Number.isSafeInteger(page) || page < 0 || page > 2147483647 ||
            !Number.isSafeInteger(size) || size < 1 || size > 100 ||
            typeof query !== "string") {
            throw new CourseApiError(400, "INVALID_FILTERS", "Check the search and pagination values.");
        }
        const params = new URLSearchParams();
        if (query.trim()) params.set("q", query.trim());
        if (categoryId !== "") params.set("categoryId", resourceId(categoryId));
        params.set("page", String(page));
        params.set("size", String(size));
        const result = await request(`${path}?${params}`);
        // The server's list is called "content"; the pages receive it as "items".
        const items = Array.isArray(result?.content) ? result.content.map(toCourse) : null;
        if (!items || !items.every(checkItem) ||
            new Set(items.map((item) => String(item.id))).size !== items.length ||
            result.page !== page || result.size !== size ||
            !Number.isSafeInteger(result.totalElements) || result.totalElements < 0 ||
            !Number.isSafeInteger(result.totalPages) || result.totalPages < 0 ||
            result.totalPages !== Math.ceil(result.totalElements / size) ||
            items.length !== Math.min(size, Math.max(0, result.totalElements - page * size))) {
            throw invalidResponse();
        }
        const { totalElements, totalPages } = result;
        return { items, page, size, totalElements, totalPages };
    }

    const searchCoursesPage = (filters) => readPage("/courses", filters, isCourse);
    return {
        // Preserve the existing catalogue loader's array contract; pagination callers
        // use searchCoursesPage to retain totals instead of silently losing them.
        searchCoursesPage,
        searchCourses: async (filters) => (await searchCoursesPage(filters)).items,
        getCourse: (id) => courseRequest(`/courses/${resourceId(id)}`, undefined, id),
        createCourse: (body) => courseRequest("/courses", { method: "POST", body }),
        updateCourse: (id, body) =>
            courseRequest(`/courses/${resourceId(id)}`, { method: "PUT", body }, id),
        publishCourse: (id) =>
            courseRequest(`/courses/${resourceId(id)}/publish`, { method: "PATCH" }, id),
        archiveCourse: (id) =>
            courseRequest(`/courses/${resourceId(id)}/archive`, { method: "PATCH" }, id),
        softDeleteCourse: (id) =>
            request(`/courses/${resourceId(id)}`, { method: "DELETE", noContent: true }),
        // Step 20: management calls for the trainer/admin pages.
        // GET /courses/manage: a trainer gets their own courses, an admin all of them, in every status.
        listManageableCourses: ({ page = 0, size = 20 } = {}) =>
            readPage("/courses/manage", { page, size }, isCourse),
        addObjective: (id, text) =>
            courseRequest(`/courses/${resourceId(id)}/objectives`, { method: "POST", body: { text } }, id),
        removeObjective: (id, objectiveId) =>
            request(`/courses/${resourceId(id)}/objectives/${resourceId(objectiveId)}`,
                { method: "DELETE", noContent: true }),
        addPrerequisite: (id, prerequisiteId) =>
            courseRequest(`/courses/${resourceId(id)}/prerequisites`,
                { method: "POST", body: { prerequisiteId: Number(resourceId(prerequisiteId)) } }, id),
        removePrerequisite: (id, prerequisiteId) =>
            request(`/courses/${resourceId(id)}/prerequisites/${resourceId(prerequisiteId)}`,
                { method: "DELETE", noContent: true }),
        // Admin only (the server answers 403 for anyone else).
        assignTrainer: (id, trainerId) =>
            courseRequest(`/courses/${resourceId(id)}/trainer`,
                { method: "PUT", body: { trainerId: Number(resourceId(trainerId)) } }, id),
        // Categories return the complete page. Future pickers must handle pagination;
        // this method must not silently claim the first page is every category.
        listCategories: (filters) => readPage("/categories", filters, isCategory),
        createCategory: (body) => categoryRequest("/categories", { method: "POST", body }),
        updateCategory: (id, body) =>
            categoryRequest(`/categories/${resourceId(id)}`, { method: "PUT", body }, id),
        softDeleteCategory: (id) =>
            request(`/categories/${resourceId(id)}`, { method: "DELETE", noContent: true }),
    };
}

// Existing imports keep working. Default calls use the shared apiClient instance.
const api = createCourseApi();
export const searchCourses = (...args) => api.searchCourses(...args);
export const searchCoursesPage = (...args) => api.searchCoursesPage(...args);
export const getCourse = (...args) => api.getCourse(...args);
export const createCourse = (...args) => api.createCourse(...args);
export const updateCourse = (...args) => api.updateCourse(...args);
export const publishCourse = (...args) => api.publishCourse(...args);
export const archiveCourse = (...args) => api.archiveCourse(...args);
export const softDeleteCourse = (...args) => api.softDeleteCourse(...args);
export const listManageableCourses = (...args) => api.listManageableCourses(...args);
export const addObjective = (...args) => api.addObjective(...args);
export const removeObjective = (...args) => api.removeObjective(...args);
export const addPrerequisite = (...args) => api.addPrerequisite(...args);
export const removePrerequisite = (...args) => api.removePrerequisite(...args);
export const assignTrainer = (...args) => api.assignTrainer(...args);
export const listCategories = (...args) => api.listCategories(...args);
export const createCategory = (...args) => api.createCategory(...args);
export const updateCategory = (...args) => api.updateCategory(...args);
export const softDeleteCategory = (...args) => api.softDeleteCategory(...args);