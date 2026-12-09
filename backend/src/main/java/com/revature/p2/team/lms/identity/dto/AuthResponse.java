package com.revature.p2.team.lms.identity.dto;

/** Login result. Shape matches the frontend: {accessToken, tokenType, expiresIn, user}. */
public record AuthResponse(String accessToken, String tokenType, long expiresIn, UserResponse user) {

    public static AuthResponse bearer(String accessToken, long expiresIn, UserResponse user) {
        return new AuthResponse(accessToken, "Bearer", expiresIn, user);
    }
}
