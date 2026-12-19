package com.syskan.lms.identity.application;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// POST /api/v1/auth/register. No role field on purpose: self-registration is always LEARNER.
// Password max 72: bcrypt ignores everything after 72 bytes.
public record RegisterRequest(
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(min = 8, max = 72) String password,
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(max = 100) String lastName) {

    // Never print the password, even in logs or error messages.
    @Override
    public String toString() {
        return "RegisterRequest[email=" + email + ", firstName=" + firstName + ", lastName=" + lastName + "]";
    }
}
