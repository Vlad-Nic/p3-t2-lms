// Error for any failed backend call. Carries the backend's ApiError JSON fields:
// status, code, message, fieldErrors and traceId (quote the traceId when reporting a bug).
export class ApiError extends Error {
    constructor(status, code, message, { fieldErrors = [], traceId = null } = {}) {
        super(message);
        this.name = "ApiError";
        this.status = status;
        this.code = code;
        this.fieldErrors = fieldErrors;
        this.traceId = traceId;
    }
}
