import { ApiError } from "../../../services/apiError.js";

// Error thrown by the auth API. Same fields as the shared ApiError.
export class AuthApiError extends ApiError {
    constructor(status, code, message, details) {
        super(status, code, message, details);
        this.name = "AuthApiError";
    }
}

// Turns any error into a message that is safe to show the user.
export function toUserMessage(error) {
    if (error instanceof ApiError) {
        if (error.status === 401) return "Invalid email or password.";
        if (error.status === 403) return "This account is inactive. Contact an administrator.";
        if (error.status === 409) return "An account with this email already exists.";
        if (error.status === 400) return error.message || "Please check the form and try again.";
    }
    return "Something went wrong. Please try again.";
}
