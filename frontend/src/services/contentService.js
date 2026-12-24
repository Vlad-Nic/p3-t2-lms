import { apiClient as sharedApiClient } from "./apiClient.js";
import { ApiError } from "./apiError.js";

export class ContentApiError extends Error {
  constructor(status, code, message, fieldErrors = []) {
    super(message);
    this.name = "ContentApiError";
    this.status = status;
    this.code = code;
    this.fieldErrors = fieldErrors;
  }
}

function validId(value) {
  if (typeof value !== "string" && typeof value !== "number") {
    return false;
  }

  const normalized = String(value).trim();
  if (!normalized) {
    return false;
  }

  const uuidPattern =
    /^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;

  return uuidPattern.test(normalized);
}

function resourceId(value) {
  const normalized = String(value ?? "").trim();

  if (!validId(normalized)) {
    throw new ContentApiError(
      400,
      "INVALID_ID",
      "A valid UUID is required."
    );
  }

  return normalized;
}

function invalidResponse() {
  return new ContentApiError(
    502,
    "INVALID_RESPONSE",
    "The server returned an invalid response."
  );
}

async function request(path, { method = "GET", body, noContent = false } = {}) {
  if (
    body !== undefined &&
    (body === null || typeof body !== "object" || Array.isArray(body))
  ) {
    throw new ContentApiError(
      400,
      "INVALID_BODY",
      "A JSON object is required."
    );
  }

  let data;
  try {
    data = await sharedApiClient.request(
      path,
      body === undefined ? { method } : { method, body }
    );
  } catch (error) {
    if (!(error instanceof ApiError)) {
      throw new ContentApiError(
        0,
        "NETWORK_ERROR",
        "Unable to reach the server."
      );
    }

    const code = /^[A-Z][A-Z0-9_]{0,99}$/.test(error.code)
      ? error.code
      : "HTTP_ERROR";

    const fields =
      error.status === 400 && Array.isArray(error.fieldErrors)
        ? error.fieldErrors
            .filter(
              (entry) =>
                typeof entry?.field === "string" &&
                typeof entry?.message === "string"
            )
            .map(({ field, message }) => ({ field, message }))
        : [];

    throw new ContentApiError(
      error.status,
      code,
      error.message || "The request could not be completed.",
      fields
    );
  }

  if (noContent) {
    if (data === null || data === undefined || data === "") {
      return undefined;
    }
    throw invalidResponse();
  }

  if (data === null || data === undefined) {
    throw invalidResponse();
  }

  return data;
}

export async function getCourseContent(courseId) {
  const data = await request(`/courses/${resourceId(courseId)}/content`);
  if (!Array.isArray(data)) {
    throw invalidResponse();
  }
  return data;
}

export async function getCourseProgress(learnerId, courseId) {
  return request(
    `/learners/${resourceId(learnerId)}/courses/${resourceId(courseId)}/progress`
  );
}

export async function updateLessonProgress(
  learnerId,
  lessonId,
  progressPercent
) {
  if (
    typeof progressPercent !== "number" ||
    Number.isNaN(progressPercent) ||
    progressPercent < 0 ||
    progressPercent > 100
  ) {
    throw new ContentApiError(
      400,
      "INVALID_PROGRESS",
      "Progress percent must be a number from 0 to 100."
    );
  }

  return request(
    `/learners/${resourceId(learnerId)}/lessons/${resourceId(lessonId)}/progress`,
    {
      method: "PUT",
      body: { progressPercent },
    }
  );
}

export async function markLessonComplete(learnerId, lessonId) {
  return request(
    `/learners/${resourceId(learnerId)}/lessons/${resourceId(lessonId)}/complete`,
    {
      method: "POST",
    }
  );
}

export async function createModule(courseId, moduleData) {
  return request(`/courses/${resourceId(courseId)}/modules`, {
    method: "POST",
    body: moduleData,
  });
}

export async function addLesson(moduleId, lessonData) {
  return request(`/modules/${resourceId(moduleId)}/lessons`, {
    method: "POST",
    body: lessonData,
  });
}

export async function addResource(lessonId, resourceData) {
  return request(`/lessons/${resourceId(lessonId)}/resources`, {
    method: "POST",
    body: resourceData,
  });
}

export async function updateModule(moduleId, moduleData) {
  return request(`/modules/${resourceId(moduleId)}`, {
    method: "PUT",
    body: moduleData,
  });
}

export async function deleteModule(moduleId) {
  return request(`/modules/${resourceId(moduleId)}`, {
    method: "DELETE",
    noContent: true,
  });
}

export async function updateLesson(lessonId, lessonData) {
  return request(`/lessons/${resourceId(lessonId)}`, {
    method: "PUT",
    body: lessonData,
  });
}

export async function deleteLesson(lessonId) {
  return request(`/lessons/${resourceId(lessonId)}`, {
    method: "DELETE",
    noContent: true,
  });
}