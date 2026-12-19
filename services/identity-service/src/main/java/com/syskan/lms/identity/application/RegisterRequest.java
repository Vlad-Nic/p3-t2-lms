package com.syskan.lms.identity.application;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.nio.charset.StandardCharsets;

// POST /api/v1/auth/register. No role field on purpose: self-registration is always LEARNER.
// Password max 72 characters AND 72 bytes: bcrypt ignores everything after 72 bytes, and
// characters like é or emoji take 2 to 4 bytes each in UTF-8.
public record RegisterRequest(
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(min = 8, max = 72) String password,
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(max = 100) String lastName) {

    public static final int BCRYPT_MAX_BYTES = 72;

    @AssertTrue(message = "password must be at most 72 bytes in UTF-8")
    public boolean isPasswordWithinBcryptLimit() {
        return password == null || password.getBytes(StandardCharsets.UTF_8).length <= BCRYPT_MAX_BYTES;
    }

    // Never print the password, even in logs or error messages.
    @Override
    public String toString() {
        return "RegisterRequest[email=" + email + ", firstName=" + firstName + ", lastName=" + lastName + "]";
    }
}
