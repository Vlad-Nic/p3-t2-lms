package com.syskan.lms.identity.application;

import jakarta.validation.constraints.NotBlank;

// POST /api/v1/auth/login.
public record LoginRequest(@NotBlank String email, @NotBlank String password) {

    // Never print the password, even in logs or error messages.
    @Override
    public String toString() {
        return "LoginRequest[email=" + email + "]";
    }
}
